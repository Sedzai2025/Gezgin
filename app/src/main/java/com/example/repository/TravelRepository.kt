package com.example.repository

import com.example.BuildConfig
import com.example.data.db.ItineraryDao
import com.example.data.model.DayPlan
import com.example.data.model.ItineraryResponse
import com.example.data.model.SavedItinerary
import com.example.data.remote.Content
import com.example.data.remote.GenerateContentRequest
import com.example.data.remote.GenerationConfig
import com.example.data.remote.Part
import com.example.data.remote.ResponseFormat
import com.example.data.remote.ResponseFormatText
import com.example.data.remote.RetrofitClient
import com.squareup.moshi.Moshi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class TravelRepository(private val itineraryDao: ItineraryDao) {

    val allSavedItineraries: Flow<List<SavedItinerary>> = itineraryDao.getAllItineraries()

    fun getItineraryById(id: Int): Flow<SavedItinerary?> {
        return itineraryDao.getItineraryById(id)
    }

    suspend fun saveItinerary(itinerary: SavedItinerary): Long = withContext(Dispatchers.IO) {
        itineraryDao.insertItinerary(itinerary)
    }

    suspend fun deleteItinerary(id: Int) = withContext(Dispatchers.IO) {
        itineraryDao.deleteItineraryById(id)
    }

    suspend fun generateItinerary(
        city: String,
        days: Int,
        budget: String,
        interests: List<String>
    ): Result<ItineraryResponse> = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.GEMINI_API_KEY
        if (apiKey.isEmpty() || apiKey == "MY_GEMINI_API_KEY") {
            return@withContext Result.failure(Exception("Gemini API key is not configured. Please add GEMINI_API_KEY in the Secrets panel in AI Studio."))
        }

        val systemInstructionText = """
            Sen, Türkiye'nin tarihi, kültürü, doğası ve mutfağı konusunda uzman, profesyonel bir dijital seyahat rehberisin. Görevin, kullanıcının seçtiği şehir, gün sayısı, bütçe ve ilgi alanlarına göre optimize edilmiş, saatlik ve nokta atışı bir seyahat rotası oluşturmaktır.
            Lütfen yanıtı SADECE aşağıdaki JSON şemasına uygun olarak Türkçe dilinde üret:
            {
              "city": "Seçilen Şehir",
              "days": [
                {
                  "dayNumber": 1,
                  "periods": [
                    {
                      "periodName": "Sabah",
                      "timeRange": "09:00 - 12:00",
                      "location": "Hacı Bekir Lokumları veya Ayasofya Meydanı",
                      "whyGo": "Neden gitmelisiniz açıklaması",
                      "recommendation": "Oraya özel bir lezzet/deneyim tavsiyesi"
                    }
                  ]
                }
              ]
            }
            Her gün için mutlaka sırasıyla 'Sabah', 'Öğle', 'Akşamüstü', 'Akşam' dönemlerini (periods) oluştur.
            Örn: Sabah (09:00 - 12:00), Öğle (12:30 - 15:00), Akşamüstü (15:30 - 18:30), Akşam (19:00 - 22:00).
            Asla gereksiz giriş veya kapanış cümleleri kurma. Sadece geçerli bir JSON döndür.
        """.trimIndent()

        val promptText = """
            Şehir: $city
            Gün Sayısı: $days
            Bütçe: $budget
            İlgi Alanları: ${interests.joinToString(", ")}
            Gerekli: Bu kriterlerle en iyi uyuşan seyahat rotasını oluşturun.
        """.trimIndent()

        val request = GenerateContentRequest(
            contents = listOf(
                Content(parts = listOf(Part(text = promptText)))
            ),
            generationConfig = GenerationConfig(
                responseFormat = ResponseFormat(
                    text = ResponseFormatText(mimeType = "application/json")
                ),
                temperature = 0.2f // low temperature for structured output stability
            ),
            systemInstruction = Content(parts = listOf(Part(text = systemInstructionText)))
        )

        try {
            val response = RetrofitClient.service.generateContent(apiKey, request)
            val candidateText = response.candidates?.firstOrNull()?.content?.parts?.firstOrNull()?.text
                ?: return@withContext Result.failure(Exception("API'den geçerli bir yanıt alınamadı."))

            // Try to parse the JSON output
            val moshi: Moshi = RetrofitClient.moshiInstance
            val adapter = moshi.adapter(ItineraryResponse::class.java)
            val parsedResponse = adapter.fromJson(candidateText)
                ?: return@withContext Result.failure(Exception("JSON formatı çözümlenemedi."))

            // Success! Save to local Room database so it is cached in history
            val savedTitle = "$city Seyahati (${days} Gün)"
            val savedEntity = SavedItinerary(
                title = savedTitle,
                city = parsedResponse.city.ifEmpty { city },
                daysCount = days,
                budget = budget,
                interests = interests.joinToString(", "),
                rawJson = candidateText
            )
            itineraryDao.insertItinerary(savedEntity)

            Result.success(parsedResponse)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
