package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.DayPlan
import com.example.data.model.ItineraryResponse
import com.example.data.model.PeriodPlan
import com.example.data.model.SavedItinerary
import com.example.ui.viewmodel.GenerationState
import com.example.ui.viewmodel.TravelViewModel
import kotlinx.coroutines.delay

@OptIn(ExperimentalAnimationApi::class, ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    viewModel: TravelViewModel,
    modifier: Modifier = Modifier
) {
    val savedItineraries by viewModel.savedItineraries.collectAsStateWithLifecycle()
    val generationState by viewModel.generationState.collectAsStateWithLifecycle()
    val selectedSavedId by viewModel.selectedSavedId.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(0) } // 0: Yeni Rota, 1: Kaydedilenler

    val isViewingRoute = generationState is GenerationState.Success || generationState is GenerationState.Error

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "🇹🇷 Gezgin",
                            fontWeight = FontWeight.Bold,
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = "Seyahat Rehberi",
                            fontWeight = FontWeight.Normal,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    }
                },
                actions = {
                    if (isViewingRoute) {
                        IconButton(
                            onClick = { viewModel.resetToIdle() },
                            modifier = Modifier.testTag("back_to_main_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Kapat")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            if (!isViewingRoute && generationState !is GenerationState.Loading) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp
                ) {
                    NavigationBarItem(
                        selected = currentTab == 0,
                        onClick = { currentTab = 0 },
                        icon = { Icon(Icons.Default.Search, contentDescription = "Yeni Rota") },
                        label = { Text("Yeni Rota") },
                        modifier = Modifier.testTag("tab_home")
                    )
                    NavigationBarItem(
                        selected = currentTab == 1,
                        onClick = { currentTab = 1 },
                        icon = { Icon(Icons.Default.Star, contentDescription = "Koleksiyonlar") },
                        label = { Text("Koleksiyonlar") },
                        modifier = Modifier.testTag("tab_history")
                    )
                }
            }
        },
        modifier = modifier
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            when (val state = generationState) {
                is GenerationState.Loading -> {
                    LoadingScreen()
                }
                is GenerationState.Success -> {
                    RouteDetailScreen(
                        itinerary = state.itinerary,
                        savedId = selectedSavedId,
                        onBack = { viewModel.resetToIdle() },
                        onDelete = { id -> viewModel.deleteSavedItinerary(id) }
                    )
                }
                is GenerationState.Error -> {
                    ErrorScreen(
                        message = state.message,
                        onRetry = { viewModel.resetToIdle() }
                    )
                }
                is GenerationState.Idle -> {
                    if (currentTab == 0) {
                        PlannerScreen(
                            onGenerate = { city, days, budget, interests ->
                                viewModel.generateTrip(city, days, budget, interests)
                            }
                        )
                    } else {
                        CollectionsScreen(
                            savedItineraries = savedItineraries,
                            onSelect = { saved -> viewModel.selectSavedItinerary(saved) },
                            onDelete = { id -> viewModel.deleteSavedItinerary(id) },
                            onNavigateToPlanner = { currentTab = 0 }
                        )
                    }
                }
            }
        }
    }
}

// --- TAB 1: NEW ITINERARY PLANNER ---

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun PlannerScreen(
    onGenerate: (city: String, days: Int, budget: String, interests: List<String>) -> Unit
) {
    var cityInput by remember { mutableStateOf("") }
    var selectedDays by remember { mutableIntStateOf(3) }
    var selectedBudget by remember { mutableStateOf("Orta Sınıf 📂") }
    val selectedInterests = remember { mutableStateListOf<String>() }

    val presetCities = listOf(
        "İstanbul" to "🏛️ Tarih & Kültür",
        "Kapadokya" to "🎈 Balonlar & Peri Bacaları",
        "Antalya" to "🌊 Deniz, Kum & Kaleiçi",
        "İzmir" to "🌅 Kordon & Efes Antik Kent",
        "Trabzon" to "🌲 Mükemmel Doğal Yaylalar",
        "Mardin" to "🧱 Tarihi Taş Evler",
        "Şanlıurfa" to "🍢 Göbeklitepe & Lezzet"
    )

    val budgetOptions = listOf("Ekonomik 🪙", "Orta Sınıf 📂", "Lüks ✨")
    
    val interestOptions = listOf(
        "Tarih & Kültür 🏛️",
        "Doğa & Manzara 🌲",
        "Gastronomi 🍢",
        "Eğlence & Etkinlik 🎡",
        "Sakinlik & Huzur 🌊"
    )

    var showError by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 32.dp)
    ) {
        // Hero Card
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp)),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBehind {
                            val brush = Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFFFFFAF5).copy(alpha = 0.05f),
                                    Color(0xFFBA5028).copy(alpha = 0.1f)
                                )
                            )
                            drawRect(brush)
                        }
                        .padding(20.dp)
                ) {
                    Text(
                        text = "Hayalinizdeki Türkiye Rotasını Çizin",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Şehrinizi seçin, bütçenizi belirleyin ve ilgi alanlarınızı işaretleyin. Yapay zekamız size özel saatlik ve lokasyon nokta atışı bir seyahat programı hazırlasın.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                    )
                }
            }
        }

        // City selection section
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "1. Gideceğiniz Şehir",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                
                OutlinedTextField(
                    value = cityInput,
                    onValueChange = {
                        cityInput = it
                        showError = false
                    },
                    placeholder = { Text("Şehir ismi giriniz (Örn: Çanakkale, Muğla)") },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Default.Place, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                    trailingIcon = {
                        if (cityInput.isNotEmpty()) {
                            IconButton(onClick = { cityInput = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Temizle")
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("city_input_field"),
                    shape = RoundedCornerShape(12.dp)
                )

                if (showError) {
                    Text(
                        text = "Lütfen seyahat etmek istediğiniz şehri girin.",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))
                
                Text(
                    text = "Popüler Şehirler:",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(presetCities) { (name, desc) ->
                        val isSelected = cityInput.equals(name, ignoreCase = true)
                        Card(
                            onClick = {
                                cityInput = name
                                showError = false
                            },
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                                contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            ),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)),
                            modifier = Modifier.height(65.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                                    .fillMaxHeight(),
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(text = name, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(
                                    text = desc,
                                    fontSize = 11.sp,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Days configuration (1-7 days)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "2. Gün Sayısı (${selectedDays} Gün)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    (1..7).forEach { day ->
                        val selected = selectedDays == day
                        FilterChip(
                            selected = selected,
                            onClick = { selectedDays = day },
                            label = { Text("$day Gün", fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("day_chip_$day")
                        )
                    }
                }
            }
        }

        // Budget Level Options
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "3. Bütçe Seviyesi",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    budgetOptions.forEach { budget ->
                        val selected = selectedBudget == budget
                        Card(
                            onClick = { selectedBudget = budget },
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f)
                            ),
                            colors = CardDefaults.cardColors(
                                containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(50.dp)
                                .testTag("budget_${budget.take(4)}")
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = budget,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        // Selected interests multi-choice chips
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "4. İlgi Alanlarınız (Çoklu Seçim)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    interestOptions.forEach { interest ->
                        val isSelected = selectedInterests.contains(interest)
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                if (isSelected) {
                                    selectedInterests.remove(interest)
                                } else {
                                    selectedInterests.add(interest)
                                }
                            },
                            label = { Text(interest) },
                            leadingIcon = {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            },
                            modifier = Modifier.testTag("interest_chip_${interest.take(4)}")
                        )
                    }
                }
            }
        }

        // CTA generate route button
        item {
            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = {
                    if (cityInput.isBlank()) {
                        showError = true
                    } else {
                        onGenerate(
                            cityInput.trim(),
                            selectedDays,
                            selectedBudget,
                            selectedInterests.toList()
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("generate_route_button"),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Search, contentDescription = null)
                    Text(
                        text = "Rota Oluştur (Yapay Zeka) 🗺️",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

// --- TAB 2: SAVED COLLECTIONS ---

@Composable
fun CollectionsScreen(
    savedItineraries: List<SavedItinerary>,
    onSelect: (SavedItinerary) -> Unit,
    onDelete: (Int) -> Unit,
    onNavigateToPlanner: () -> Unit
) {
    if (savedItineraries.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(50.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text("🎒", fontSize = 48.sp)
            }
            Spacer(modifier = Modifier.height(24.dp))
            Text(
                text = "Koleksiyonunuz Boş",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Henüz seyahat rotası kaydetmediniz. Yeni bir yolculuk planlayarak rotanızı kaydedebilirsiniz.",
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = onNavigateToPlanner,
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(text = "Hemen Kendi Rotanı Oluştur")
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "Gezdiğim ve Kaydettiğim Rotalar",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
            }

            items(savedItineraries, key = { it.id }) { item ->
                Card(
                    onClick = { onSelect(item) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("saved_itinerary_card_${item.id}"),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    ),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f), RoundedCornerShape(12.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("📍", fontSize = 22.sp)
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Bütçe: ${item.budget} • Alt Seçenekler: ${item.interests.ifEmpty { "Genel" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        IconButton(
                            onClick = { onDelete(item.id) },
                            modifier = Modifier.testTag("delete_saved_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Rotayı Sil",
                                tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }
        }
    }
}

// --- SCREEN: LOADING COMPONENT WITH TIMED ROTATING TURKISH TIPS ---

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun LoadingScreen() {
    val loadingTips = listOf(
        "Kapadokya'da sabahın erken saatlerinde gökyüzünde süzülen renkli sıcak hava balonlarını izlemek, ömür boyu unutulmayacak bir deneyim sunar. 🎈",
        "Efes Antik Kenti'nde bulunan Celsius Kütüphanesi, döneminin en zengin kütüphanelerinden biri olup görkemli sütunlarıyla mimari bir harikadır. 🏛️",
        "Gaziantep mutfağı, UNESCO gastronomi tescilli olup baklavası ve kebapları ile lezzet keşiflerinin vazgeçilmez noktasıdır. 🍢",
        "Sümela Manastırı, Karadeniz ormanlarının içinde sarp bir kayalıkta yüzyıllardır doğaya meydan okuyan gizemli bir tarihi yapıdır. 🌲",
        "Türkiye'de çay ikramı içten bir hoş geldin ve sohbet başlatma sembolüdür; size uzatılan küçük ince belli bardağı asla geri çevirmeyin. ☕",
        "Göbeklitepe, Şanlıurfa yakınlarında kurulu olup insanlık tarihinin bilinen en eski inanç ve tapınak merkezidir. M.Ö. 9600 yılına tarihlenir. 🧭",
        "Mavi yolculukların gözdesi Muğla koyları ve Ölüdeniz, turkuaz rengi pürüzsüz sularıyla dünyanın en kusursuz plajlarına ev sahipliği yapar. 🌊"
    )

    var tipIndex by remember { mutableIntStateOf(0) }

    LaunchedEffect(Unit) {
        while (true) {
            delay(5000)
            tipIndex = (tipIndex + 1) % loadingTips.size
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .testTag("loading_screen"),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator(
            color = MaterialTheme.colorScheme.primary,
            strokeWidth = 4.dp,
            modifier = Modifier.size(56.dp)
        )
        
        Spacer(modifier = Modifier.height(32.dp))
        
        Text(
            text = "Yapay Zeka Rotası Hazırlanıyor...",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Yenilikçi dijital rehberimiz sizin için en nokta atışı ve saatlik etkinlikleri düzenliyor. Lütfen bekleyin.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(48.dp))

        AnimatedContent(
            targetState = tipIndex,
            transitionSpec = {
                fadeIn(animationSpec = spring()) + slideInVertically { it / 2 } with
                        fadeOut(animationSpec = spring()) + slideOutVertically { -it / 2 }
            },
            label = "tip_transition"
        ) { index ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.1f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "💡 Gezgin Bilgisi",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = loadingTips[index],
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        lineHeight = 22.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f)
                    )
                }
            }
        }
    }
}

// --- SCREEN: DETAILED ITINERARY RENDERER (TIMELINE VIEW) ---

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RouteDetailScreen(
    itinerary: ItineraryResponse,
    savedId: Int?,
    onBack: () -> Unit,
    onDelete: (Int) -> Unit
) {
    var selectedDayIndex by remember { mutableIntStateOf(0) }

    val daysCount = itinerary.days.size
    val currentDayPlan: DayPlan? = itinerary.days.getOrNull(selectedDayIndex)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("itinerary_success_screen")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .gradientBackgroundHeader(
                    MaterialTheme.colorScheme.primary,
                    MaterialTheme.colorScheme.tertiary
                )
                .padding(horizontal = 20.dp, vertical = 24.dp)
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = Color.White.copy(alpha = 0.2f)
                        ),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "Geri",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = itinerary.city.uppercase(),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Badge(containerColor = Color.White.copy(alpha = 0.25f), contentColor = Color.White) {
                        Text("${daysCount} Günlük Program", modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp), fontWeight = FontWeight.Bold)
                    }
                    Badge(containerColor = Color.White.copy(alpha = 0.25f), contentColor = Color.White) {
                        Text("Yapay Zeka Rehberi", modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                    }
                }
            }
        }

        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(vertical = 12.dp, horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(daysCount) { index ->
                val isSelected = selectedDayIndex == index
                val label = "${index + 1}. Gün"
                
                FilterChip(
                    selected = isSelected,
                    onClick = { selectedDayIndex = index },
                    label = { Text(label, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        containerColor = MaterialTheme.colorScheme.surface,
                        labelColor = MaterialTheme.colorScheme.onSurface
                    ),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.testTag("day_tab_$index")
                )
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f), thickness = 1.dp)

        if (currentDayPlan != null) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Text(
                        text = "⏳ Günlük Saatlik Programı",
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }

                items(currentDayPlan.periods) { period ->
                    PeriodTimelineItem(period = period)
                }

                if (savedId != null) {
                    item {
                        Spacer(modifier = Modifier.height(16.dp))
                        OutlinedButton(
                            onClick = { onDelete(savedId) },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("delete_this_route_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Bu Rotayı Koleksiyondan Sil")
                        }
                    }
                }
            }
        }
    }
}

// Timeline Period Item styling
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PeriodTimelineItem(period: PeriodPlan) {
    val isEvening = period.periodName.equals("Akşam", ignoreCase = true) || 
                    period.periodName.equals("Night", ignoreCase = true) || 
                    period.periodName.contains("Akşam", ignoreCase = true)

    val cardBgColor = if (isEvening) Color(0xFF211F26) else MaterialTheme.colorScheme.surface
    val cardBorderColor = if (isEvening) Color(0xFF3B383E) else Color(0xFFE6E0E9)
    val periodTagBg = if (isEvening) Color(0xFF3B383E) else MaterialTheme.colorScheme.primary.copy(alpha = 0.1f)
    val periodTagText = if (isEvening) Color(0xFFFFB4A2) else MaterialTheme.colorScheme.primary

    val mainTextColor = if (isEvening) Color.White else MaterialTheme.colorScheme.onSurface
    val subTextColor = if (isEvening) Color(0xFFCAC4D0) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
    val timeTextColor = if (isEvening) Color(0xFFCAC4D0) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
    
    val tipBgColor = if (isEvening) Color(0xFF3B383E) else MaterialTheme.colorScheme.primary.copy(alpha = 0.05f)
    val tipTitleColor = if (isEvening) Color(0xFFFFB4A2) else MaterialTheme.colorScheme.primary
    val tipTextColor = if (isEvening) Color.White else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.9f)
    val dividerColor = if (isEvening) Color(0xFF3E3A42) else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.05f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(36.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(8.dp))
                    .border(3.dp, MaterialTheme.colorScheme.background, RoundedCornerShape(8.dp))
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .width(2.dp)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.3f))
            )
        }

        Card(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            colors = CardDefaults.cardColors(
                containerColor = cardBgColor
            ),
            border = BorderStroke(1.dp, cardBorderColor),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = period.periodName.uppercase(),
                        color = periodTagText,
                        fontWeight = FontWeight.ExtraBold,
                        style = MaterialTheme.typography.labelLarge,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .background(
                                periodTagBg,
                                RoundedCornerShape(6.dp)
                            )
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                    Text(
                        text = period.timeRange,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = timeTextColor
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("📍", fontSize = 18.sp)
                    Text(
                        text = period.location,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = mainTextColor
                    )
                }

                Text(
                    text = period.whyGo,
                    style = MaterialTheme.typography.bodyMedium,
                    color = subTextColor,
                    lineHeight = 20.sp
                )

                HorizontalDivider(color = dividerColor)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            tipBgColor,
                            shape = RoundedCornerShape(10.dp)
                        )
                        .padding(12.dp)
                ) {
                    Text(
                        text = "💡",
                        fontSize = 18.sp,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                    Column {
                        Text(
                            text = "Lezzet & Deneyim Tavsiyesi:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = tipTitleColor
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = period.recommendation,
                            style = MaterialTheme.typography.bodySmall,
                            color = tipTextColor
                        )
                    }
                }
            }
        }
    }
}

// --- SCREEN: ERROR STATE ---

@Composable
fun ErrorScreen(
    message: String,
    onRetry: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(40.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text("⚠️", fontSize = 36.sp)
        }
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "Hata Oluştu",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.error
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = message,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onRetry,
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.testTag("error_retry_button")
        ) {
            Text(text = "Yeniden Dene")
        }
    }
}

// Gradient Modifier Extension Helper
fun Modifier.gradientBackgroundHeader(primary: Color, tertiary: Color) = this.drawBehind {
    val brush = Brush.verticalGradient(
        colors = listOf(primary, tertiary)
    )
    drawRect(brush)
}
