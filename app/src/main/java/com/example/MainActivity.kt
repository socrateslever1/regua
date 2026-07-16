package com.example

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.theme.MyApplicationTheme
import kotlinx.coroutines.launch

import androidx.lifecycle.ViewModelProvider

class MainActivity : ComponentActivity() {
    private lateinit var mainViewModel: MainViewModel

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        mainViewModel = ViewModelProvider(this)[MainViewModel::class.java]
        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            val config by mainViewModel.overlayConfig.collectAsStateWithLifecycle()
            
            val isDarkTheme = when (config.theme) {
                "light" -> false
                "dark" -> true
                else -> isSystemInDarkTheme()
            }

            MyApplicationTheme(darkTheme = isDarkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppContent(
                        viewModel = mainViewModel,
                        windowSizeClass = windowSizeClass
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Refresh permissions check when user returns to the app
        mainViewModel.checkPermissions()
    }
}

@Composable
fun AppContent(
    viewModel: MainViewModel,
    windowSizeClass: androidx.compose.material3.windowsizeclass.WindowSizeClass
) {
    val config by viewModel.overlayConfig.collectAsStateWithLifecycle()
    val context = LocalContext.current

    // Observe permission states
    val isOverlayGranted by viewModel.isOverlayPermissionGranted.collectAsStateWithLifecycle()
    val isNotificationGranted by viewModel.isNotificationPermissionGranted.collectAsStateWithLifecycle()

    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showHelpDialog by remember { mutableStateOf(false) }

    // Onboarding flow
    if (!config.onboardingCompleted) {
        OnboardingScreen(
            windowSizeClass = windowSizeClass,
            onFinished = {
                viewModel.updateOnboardingCompleted(true)
                if (!isOverlayGranted) {
                    requestOverlayPermission(context)
                }
            }
        )
    } else {
        MainDashboard(
            viewModel = viewModel,
            config = config,
            isOverlayGranted = isOverlayGranted,
            isNotificationGranted = isNotificationGranted,
            windowSizeClass = windowSizeClass,
            onShowPrivacy = { showPrivacyDialog = true },
            onShowHelp = { showHelpDialog = true }
        )
    }

    if (showHelpDialog) {
        HelpDialog(onDismiss = { showHelpDialog = false })
    }

    if (showPrivacyDialog) {
        PrivacyDialog(onDismiss = { showPrivacyDialog = false })
    }
}

@Composable
fun OnboardingScreen(
    windowSizeClass: androidx.compose.material3.windowsizeclass.WindowSizeClass,
    onFinished: () -> Unit
) {
    val isExpanded = windowSizeClass.widthSizeClass == WindowWidthSizeClass.Expanded
    var step by remember { mutableStateOf(1) }
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(if (isExpanded) 48.dp else 24.dp)
            .statusBarsPadding()
            .navigationBarsPadding(),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Icon or Illustration Area
        if (isExpanded) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                val icon = when (step) {
                    1 -> Icons.Default.FilterCenterFocus
                    2 -> Icons.Default.MenuBook
                    else -> Icons.Default.PrivacyTip
                }
                
                val iconColor = MaterialTheme.colorScheme.primary
                
                Box(
                    modifier = Modifier
                        .size(200.dp)
                        .shadow(4.dp, CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier.size(100.dp)
                    )
                }

                Spacer(modifier = Modifier.width(64.dp))

                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        fadeIn() togetherWith fadeOut()
                    },
                    label = "step_content",
                    modifier = Modifier.weight(1f)
                ) { targetStep ->
                    Column(
                        horizontalAlignment = Alignment.Start,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val title = when (targetStep) {
                            1 -> "Foco Concentrado"
                            2 -> "Compatibilidade Total"
                            else -> "Sua Privacidade em Primeiro Lugar"
                        }
                        val description = when (targetStep) {
                            1 -> context.getString(R.string.onboarding_step1)
                            2 -> context.getString(R.string.onboarding_step2)
                            else -> context.getString(R.string.onboarding_step3)
                        }

                        Text(
                            text = title,
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Start,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(24.dp))
                        Text(
                            text = description,
                            style = MaterialTheme.typography.headlineSmall,
                            textAlign = TextAlign.Start,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                val icon = when (step) {
                    1 -> Icons.Default.FilterCenterFocus
                    2 -> Icons.Default.MenuBook
                    else -> Icons.Default.PrivacyTip
                }
                
                val iconColor = MaterialTheme.colorScheme.primary
                
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .shadow(4.dp, CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier.size(64.dp)
                    )
                }

                Spacer(modifier = Modifier.height(32.dp))

                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        fadeIn() togetherWith fadeOut()
                    },
                    label = "step_content"
                ) { targetStep ->
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val title = when (targetStep) {
                            1 -> "Foco Concentrado"
                            2 -> "Compatibilidade Total"
                            else -> "Sua Privacidade em Primeiro Lugar"
                        }
                        val description = when (targetStep) {
                            1 -> context.getString(R.string.onboarding_step1)
                            2 -> context.getString(R.string.onboarding_step2)
                            else -> context.getString(R.string.onboarding_step3)
                        }

                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = description,
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Center,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }
        }

        // Stepper Indicators & Navigation
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth()
        ) {
            // Step Dots
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(bottom = 24.dp)
            ) {
                repeat(3) { index ->
                    val isSelected = index + 1 == step
                    val width = if (isSelected) 24.dp else 8.dp
                    val color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                    Box(
                        modifier = Modifier
                            .height(8.dp)
                            .width(width)
                            .clip(CircleShape)
                            .background(color)
                    )
                }
            }

            // Next / Permission Call block on Step 3
            if (step == 3) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = context.getString(R.string.onboarding_why_permission_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = context.getString(R.string.onboarding_why_permission_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                        )
                    }
                }
            }

            Button(
                onClick = {
                    if (step < 3) {
                        step++
                    } else {
                        onFinished()
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .testTag("onboarding_next_button")
            ) {
                Text(
                    text = if (step < 3) context.getString(R.string.next) else context.getString(R.string.start),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainDashboard(
    viewModel: MainViewModel,
    config: OverlayConfig,
    isOverlayGranted: Boolean,
    isNotificationGranted: Boolean,
    windowSizeClass: androidx.compose.material3.windowsizeclass.WindowSizeClass,
    onShowPrivacy: () -> Unit,
    onShowHelp: () -> Unit
) {
    val isExpanded = windowSizeClass.widthSizeClass == WindowWidthSizeClass.Expanded
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            viewModel.checkPermissions()
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet {
                Column(
                    modifier = Modifier
                        .padding(16.dp)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Text(
                        text = "Ajustes Rápidos da Régua",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    
                    HorizontalDivider()

                    // Color Selector
                    Text(
                        text = context.getString(R.string.ruler_color),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    ColorGridSelector(
                        selectedColor = config.colorName,
                        onColorSelected = { viewModel.updateColorName(it) }
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    // Opacity Selector
                    Text(
                        text = context.getString(R.string.ruler_opacity),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Slider(
                        value = config.transparency,
                        onValueChange = { viewModel.updateTransparency(it) },
                        valueRange = 0.10f..0.70f,
                        steps = 5,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "${(config.transparency * 100).toInt()}%",
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.End,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.weight(1f))

                    Button(
                        onClick = { scope.launch { drawerState.close() } },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Fechar Menu")
                    }
                }
            }
        }
    ) {
        val isDarkTheme = when (config.theme) {
            "light" -> false
            "dark" -> true
            else -> isSystemInDarkTheme()
        }
        val scaffoldBgColor = if (isDarkTheme) Color(0xFF141218) else Color(0xFFFDF8FF)

        Scaffold(
            containerColor = scaffoldBgColor,
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .background(Color(0xFF6750A4), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FilterCenterFocus,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Régua Foco",
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.titleLarge,
                                letterSpacing = (-0.5).sp
                            )
                        }
                    },
                    navigationIcon = {
                        Box(
                            modifier = Modifier
                                .padding(start = 8.dp)
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                                .clickable { scope.launch { drawerState.open() } },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Menu,
                                contentDescription = "Menu lateral",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    },
                    actions = {
                        Box(
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f))
                                .clickable { onShowPrivacy() },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Default.Security,
                                contentDescription = "Privacidade",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = Color.Transparent,
                        titleContentColor = MaterialTheme.colorScheme.onBackground
                    )
                )
            },
            bottomBar = {
                val footerBg = if (isDarkTheme) Color(0xFF141218) else Color(0xFFFDF8FF)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(footerBg)
                        .navigationBarsPadding()
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(28.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Inicio tab
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.clickable { /* Already on Inicio */ }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 48.dp, height = 30.dp)
                                    .background(Color(0xFFEADDFF), RoundedCornerShape(15.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Home,
                                    contentDescription = null,
                                    tint = Color(0xFF381E72),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = "Início",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }

                        // Privacidade tab
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clickable { onShowPrivacy() }
                                .alpha(0.6f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 48.dp, height = 30.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Security,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = "Privacidade",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }

                        // Ajuda tab
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .clickable { 
                                    onShowHelp()
                                }
                                .alpha(0.6f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 48.dp, height = 30.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onBackground,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Text(
                                text = "Ajuda",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxHeight()
                        .widthIn(max = 840.dp)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                // Header Banner
                item {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = context.getString(R.string.app_desc),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                // Bento Card - Permission Status
                item {
                    val statusColor = if (isOverlayGranted) Color(0xFF381E72) else MaterialTheme.colorScheme.onErrorContainer
                    val statusBg = if (isOverlayGranted) Color(0xFFD0BCFF) else MaterialTheme.colorScheme.errorContainer
                    val cardBg = if (isDarkTheme) Color(0xFF232128) else Color(0xFFE6E1E5)
                    
                    BentoCard(
                        containerColor = cardBg,
                        borderColor = Color.Transparent
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "PERMISSÕES",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.5.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (isOverlayGranted) "Sobreposição Ativa" else "Sobreposição Necessária",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(statusBg)
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(statusColor, CircleShape)
                                    )
                                    Text(
                                        text = if (isOverlayGranted) "CONCEDIDO" else "PENDENTE",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = statusColor
                                    )
                                }
                            }
                        }

                        if (!isOverlayGranted) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = { requestOverlayPermission(context) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.error
                                )
                            ) {
                                Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Conceder Permissão", fontWeight = FontWeight.Bold)
                            }
                        }

                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !isNotificationGranted) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = {
                                    notificationLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.secondary
                                )
                            ) {
                                Icon(Icons.Default.Notifications, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Permitir Notificações", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Live Preview Card (Bento Rounded)
                item {
                    PreviewCard(config = config)
                }

                // Side-by-Side Quick Settings (Cor and Modo)
                item {
                    val bentoBg = if (isDarkTheme) Color(0xFF232128) else Color(0xFFFEF7FF)
                    
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Quick Settings: Color Selection (Left Pane)
                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 175.dp),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = bentoBg),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "COR",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.5.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                                
                                Spacer(modifier = Modifier.height(8.dp))

                                val colorsList = listOf(
                                    "green" to Color(0xFF81C784),
                                    "yellow" to Color(0xFFFFF176),
                                    "blue" to Color(0xFF64B5F6),
                                    "pink" to Color(0xFFF06292),
                                    "purple" to Color(0xFFBA68C8),
                                    "grey" to Color(0xFFB0BEC5)
                                )
                                
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        colorsList.take(3).forEach { (name, color) ->
                                            val isSelected = config.colorName == name
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(color)
                                                    .border(
                                                        border = BorderStroke(
                                                            width = if (isSelected) 2.5.dp else 1.dp,
                                                            color = if (isSelected) Color(0xFF6750A4) else Color.Black.copy(alpha = 0.15f)
                                                        ),
                                                        shape = CircleShape
                                                    )
                                                    .clickable { viewModel.updateColorName(name) }
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        colorsList.drop(3).forEach { (name, color) ->
                                            val isSelected = config.colorName == name
                                            Box(
                                                modifier = Modifier
                                                    .size(28.dp)
                                                    .clip(CircleShape)
                                                    .background(color)
                                                    .border(
                                                        border = BorderStroke(
                                                            width = if (isSelected) 2.5.dp else 1.dp,
                                                            color = if (isSelected) Color(0xFF6750A4) else Color.Black.copy(alpha = 0.15f)
                                                        ),
                                                        shape = CircleShape
                                                    )
                                                    .clickable { viewModel.updateColorName(name) }
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                val displayName = when (config.colorName) {
                                    "green" -> "Verde Calmo"
                                    "yellow" -> "Amarelo Foco"
                                    "blue" -> "Azul Suave"
                                    "pink" -> "Rosa Leitura"
                                    "purple" -> "Roxo Místico"
                                    else -> "Cinza Neutro"
                                }
                                Text(
                                    text = displayName,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF6750A4)
                                )
                            }
                        }

                        // Quick Settings: Mode Selection (Right Pane)
                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 175.dp),
                            shape = RoundedCornerShape(24.dp),
                            colors = CardDefaults.cardColors(containerColor = bentoBg),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "MODO",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.5.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                                
                                Spacer(modifier = Modifier.height(10.dp))

                                Column(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    val isHighlightSelected = config.mode == 0
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isHighlightSelected) Color(0xFF6750A4) else Color.Transparent)
                                            .border(
                                                1.dp,
                                                if (isHighlightSelected) Color.Transparent else MaterialTheme.colorScheme.outlineVariant,
                                                RoundedCornerShape(12.dp)
                                            )
                                            .clickable { viewModel.updateMode(0) }
                                            .padding(horizontal = 8.dp, vertical = 8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "DESTAQUE",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isHighlightSelected) Color.White else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                                            )
                                            if (isHighlightSelected) {
                                                Icon(
                                                    Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                    }

                                    val isWindowSelected = config.mode == 1
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isWindowSelected) Color(0xFF6750A4) else Color.Transparent)
                                            .border(
                                                1.dp,
                                                if (isWindowSelected) Color.Transparent else MaterialTheme.colorScheme.outlineVariant,
                                                RoundedCornerShape(12.dp)
                                            )
                                            .clickable { viewModel.updateMode(1) }
                                            .padding(horizontal = 8.dp, vertical = 8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "JANELA",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isWindowSelected) Color.White else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                            )
                                            if (isWindowSelected) {
                                                Icon(
                                                    Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                    }

                                    val isUltraSelected = config.mode == 2
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isUltraSelected) Color(0xFF6750A4) else Color.Transparent)
                                            .border(
                                                1.dp,
                                                if (isUltraSelected) Color.Transparent else MaterialTheme.colorScheme.outlineVariant,
                                                RoundedCornerShape(12.dp)
                                            )
                                            .clickable { viewModel.updateMode(2) }
                                            .padding(horizontal = 8.dp, vertical = 8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "ULTRA FOCO",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isUltraSelected) Color.White else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                            )
                                            if (isUltraSelected) {
                                                Icon(
                                                    Icons.Default.Check,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Primary Activation Bento Card
                item {
                    val isRunning = config.rulerEnabled
                    val containerColor = if (isRunning) Color(0xFFB3261E) else Color(0xFF6750A4)
                    
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(4.dp, RoundedCornerShape(24.dp))
                            .testTag("ruler_toggle_button"),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = containerColor,
                            contentColor = Color.White
                        ),
                        onClick = {
                            if (!isOverlayGranted) {
                                requestOverlayPermission(context)
                                Toast.makeText(context, "Por favor, conceda a permissão de sobreposição primeiro.", Toast.LENGTH_LONG).show()
                            } else {
                                viewModel.toggleRuler(context)
                            }
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp, horizontal = 24.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isRunning) Icons.Default.StopCircle else Icons.Default.PlayCircleFilled,
                                contentDescription = null,
                                modifier = Modifier.size(26.dp),
                                tint = Color.White
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = if (isRunning) "DESATIVAR RÉGUA" else "ATIVAR RÉGUA AGORA",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 1.sp,
                                color = Color.White
                            )
                        }
                    }
                }

                // Bento Card - Ruler Dimensions
                item {
                    BentoCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Height, contentDescription = null, tint = Color(0xFF6750A4))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "DIMENSÕES E CANTOS",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.5.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        }
                        
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                        // Height Slider
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Altura da Régua",
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "${config.height} dp",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF6750A4)
                                )
                            }
                            Slider(
                                value = config.height.toFloat(),
                                onValueChange = { viewModel.updateHeight(it.toInt()) },
                                valueRange = 32f..180f,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        // Corner Radius Slider
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Arredondamento de Cantos",
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "${config.cornerRadius} dp",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF6750A4)
                                )
                            }
                            Slider(
                                value = config.cornerRadius.toFloat(),
                                onValueChange = { viewModel.updateCornerRadius(it.toInt()) },
                                valueRange = 0f..24f,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Bento Card - Visibility and Effects
                item {
                    BentoCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Visibility, contentDescription = null, tint = Color(0xFF6750A4))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "VISIBILIDADE & EFEITOS",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.5.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        }
                        
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                        // Opacity Slider
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Opacidade / Transparência",
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "${(config.transparency * 100).toInt()}%",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF6750A4)
                                )
                            }
                            Slider(
                                value = config.transparency,
                                onValueChange = { viewModel.updateTransparency(it) },
                                valueRange = 0.10f..0.70f,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        // Dim Intensity Slider
                        if (config.mode == 1) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Intensidade do Escurecimento",
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = "${(config.dimIntensity * 100).toInt()}%",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF6750A4)
                                    )
                                }
                                Slider(
                                    value = config.dimIntensity,
                                    onValueChange = { viewModel.updateDimIntensity(it) },
                                    valueRange = 0.0f..0.9f,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }

                // Bento Card - Contrast and Side Handles
                item {
                    BentoCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Tune, contentDescription = null, tint = Color(0xFF6750A4))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "CONTROLES & APARÊNCIA",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.5.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        }
                        
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                        // Border Contrast
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "Borda de Alto Contraste",
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = "Adiciona contorno para melhor legibilidade",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                            }
                            Switch(
                                checked = config.borderContrast,
                                onCheckedChange = { viewModel.updateBorderContrast(it) }
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Handle Position
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Posição da Alça de Controle",
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                                @Composable
                                fun HandlePositionSelector(config: OverlayConfig, viewModel: MainViewModel) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        FilledTonalButton(
                                            onClick = { viewModel.updateHandlePosition("left") },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.filledTonalButtonColors(
                                                containerColor = if (config.handlePosition == "left") Color(0xFF6750A4) else MaterialTheme.colorScheme.surfaceVariant,
                                                contentColor = if (config.handlePosition == "left") Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                            ),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Default.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Esquerda")
                                        }
                                        FilledTonalButton(
                                            onClick = { viewModel.updateHandlePosition("right") },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.filledTonalButtonColors(
                                                containerColor = if (config.handlePosition == "right") Color(0xFF6750A4) else MaterialTheme.colorScheme.surfaceVariant,
                                                contentColor = if (config.handlePosition == "right") Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                            ),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("Direita")
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Icon(Icons.Default.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                                HandlePositionSelector(config = config, viewModel = viewModel)
                        }
                    }
                }

                // Bento Card - Theme and System settings
                item {
                    BentoCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Settings, contentDescription = null, tint = Color(0xFF6750A4))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "TEMA & OPÇÕES DO SISTEMA",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.5.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        }
                        
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                        // Theme Selection Row
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Aparência do Aplicativo",
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                val themes = listOf("system", "light", "dark")
                                themes.forEach { t ->
                                    val label = when (t) {
                                        "light" -> "Claro"
                                        "dark" -> "Escuro"
                                        else -> "Automático"
                                    }
                                    val isSelected = config.theme == t

                                    FilledTonalButton(
                                        onClick = { viewModel.updateTheme(t) },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.filledTonalButtonColors(
                                            containerColor = if (isSelected) Color(0xFF6750A4) else MaterialTheme.colorScheme.surfaceVariant,
                                            contentColor = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.weight(1f),
                                        contentPadding = PaddingValues(0.dp)
                                    ) {
                                        Text(label, fontSize = 12.sp)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(4.dp))

                        // Restore Defaults Button
                        OutlinedButton(
                            onClick = { viewModel.restoreDefaults() },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, Color(0xFF6750A4))
                        ) {
                            Icon(Icons.Default.SettingsBackupRestore, contentDescription = null, tint = Color(0xFF6750A4))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Restaurar Padrões de Fábrica", color = Color(0xFF6750A4), fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Bento Card - Instructions
                item {
                    BentoCard(
                        containerColor = if (isDarkTheme) Color(0xFF1D1B20) else Color.White
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null, tint = Color(0xFF6750A4))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "COMO USAR",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.5.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        }
                        
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.Top) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .background(Color(0xFFEADDFF), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("1", fontWeight = FontWeight.Bold, color = Color(0xFF381E72), fontSize = 12.sp)
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Toque no botão 'ATIVAR RÉGUA' no topo da tela para iniciar.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Row(verticalAlignment = Alignment.Top) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .background(Color(0xFFEADDFF), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("2", fontWeight = FontWeight.Bold, color = Color(0xFF381E72), fontSize = 12.sp)
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Arraste a alça lateral para mover a régua para cima e para baixo em qualquer aplicativo.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                            Row(verticalAlignment = Alignment.Top) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .background(Color(0xFFEADDFF), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("3", fontWeight = FontWeight.Bold, color = Color(0xFF381E72), fontSize = 12.sp)
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "Toque nos botões da notificação fixa para fechar ou bloquear a posição da régua instantaneamente.",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
}

@Composable
fun PreviewCard(config: OverlayConfig) {
    BentoCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Visibility, contentDescription = null, tint = Color(0xFF6750A4))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = LocalContext.current.getString(R.string.ruler_preview).uppercase(),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.5.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
        }
        
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))

        // Interactive Mock Content Box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                .background(if (isSystemInDarkTheme()) Color(0xFF141218) else Color(0xFFFDF8FF))
                .padding(12.dp)
        ) {
            // Background Text
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                repeat(6) { index ->
                    Text(
                        text = when (index) {
                            0 -> "A leitura é para o intelecto o que o exercício é para o corpo."
                            1 -> "O foco é a habilidade de canalizar toda a atenção mental para"
                            2 -> "uma única linha de raciocínio, eliminando distrações e ruídos."
                            3 -> "Usar a Régua Foco ajuda a guiar seus olhos e a fixar seu cérebro"
                            4 -> "no parágrafo atual, aumentando sua velocidade e compreensão."
                            else -> "Experimente ajustar a altura e a cor abaixo para seu gosto."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f),
                        lineHeight = 18.sp
                    )
                }
            }

            // Draw the dynamic ruler preview inside the box
            val colorVal = when (config.colorName) {
                "green" -> 0xFF81C784
                "yellow" -> 0xFFFFF176
                "blue" -> 0xFF64B5F6
                "pink" -> 0xFFF06292
                "purple" -> 0xFFBA68C8
                "grey" -> 0xFFB0BEC5
                else -> 0xFFFFF176
            }
            val rulerColor = Color(colorVal).copy(alpha = config.transparency)
            val roundedShape = RoundedCornerShape(config.cornerRadius.dp)

            if (config.mode == 0) {
                // Highlight Mode Preview: A centered horizontal banner
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .height((config.height / 2).dp) // Scaled down for preview card
                        .clip(roundedShape)
                        .background(rulerColor)
                        .then(
                            if (config.borderContrast) {
                                Modifier.border(1.dp, Color.Black.copy(alpha = 0.3f), roundedShape)
                            } else {
                                Modifier
                            }
                        )
                )
            } else {
                // Focus Window Mode Preview: Center is clean, top and bottom are dimmed
                val dimColor = Color.Black.copy(alpha = config.dimIntensity)
                val focusHeight = (config.height / 2).dp
                
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .background(dimColor)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(focusHeight)
                            .background(Color.Transparent)
                            .then(
                                if (config.borderContrast) {
                                    Modifier.border(1.dp, Color.White.copy(alpha = 0.4f))
                                } else {
                                    Modifier
                                }
                            )
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .background(dimColor)
                    )
                }
            }
        }
    }
}

@Composable
fun CustomizationCard(viewModel: MainViewModel, config: OverlayConfig) {
    val context = LocalContext.current

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = context.getString(R.string.customization_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            HorizontalDivider()

            // Ruler Mode selection
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = context.getString(R.string.ruler_mode),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = { viewModel.updateMode(0) },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (config.mode == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (config.mode == 0) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(context.getString(R.string.mode_highlight))
                    }
                    FilledTonalButton(
                        onClick = { viewModel.updateMode(1) },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (config.mode == 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (config.mode == 1) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(context.getString(R.string.mode_focus_window))
                    }
                }
            }

            // Height Slider (32dp to 180dp)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = context.getString(R.string.ruler_height),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "${config.height} dp",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Slider(
                    value = config.height.toFloat(),
                    onValueChange = { viewModel.updateHeight(it.toInt()) },
                    valueRange = 32f..180f,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Opacity Slider (10% to 70%)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = context.getString(R.string.ruler_opacity),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "${(config.transparency * 100).toInt()}%",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Slider(
                    value = config.transparency,
                    onValueChange = { viewModel.updateTransparency(it) },
                    valueRange = 0.10f..0.70f,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Dim intensity slider (Only in Focus Window mode)
            if (config.mode == 1) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = context.getString(R.string.dim_intensity),
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "${(config.dimIntensity * 100).toInt()}%",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Slider(
                        value = config.dimIntensity,
                        onValueChange = { viewModel.updateDimIntensity(it) },
                        valueRange = 0.0f..0.9f,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Color Grid
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = context.getString(R.string.ruler_color),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                ColorGridSelector(
                    selectedColor = config.colorName,
                    onColorSelected = { viewModel.updateColorName(it) }
                )
            }

            // Corner Radius (0dp to 24dp)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = context.getString(R.string.corner_radius),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "${config.cornerRadius} dp",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
                Slider(
                    value = config.cornerRadius.toFloat(),
                    onValueChange = { viewModel.updateCornerRadius(it.toInt()) },
                    valueRange = 0f..24f,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Handle Position selection
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = context.getString(R.string.handle_position),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = { viewModel.updateHandlePosition("left") },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (config.handlePosition == "left") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (config.handlePosition == "left") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(context.getString(R.string.handle_left))
                    }
                    FilledTonalButton(
                        onClick = { viewModel.updateHandlePosition("right") },
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (config.handlePosition == "right") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (config.handlePosition == "right") MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        ),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(context.getString(R.string.handle_right))
                    }
                }
            }

            // Border Contrast & Theme settings
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = context.getString(R.string.contrast_border),
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Switch(
                        checked = config.borderContrast,
                        onCheckedChange = { viewModel.updateBorderContrast(it) }
                    )
                }

                HorizontalDivider()

                Text(
                    text = context.getString(R.string.theme_selection),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val themes = listOf("system", "light", "dark")
                    themes.forEach { t ->
                        val label = when (t) {
                            "light" -> context.getString(R.string.theme_light)
                            "dark" -> context.getString(R.string.theme_dark)
                            else -> context.getString(R.string.theme_system)
                        }
                        val isSelected = config.theme == t

                        FilledTonalButton(
                            onClick = { viewModel.updateTheme(t) },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                            ),
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(label, fontSize = 12.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ColorGridSelector(
    selectedColor: String,
    onColorSelected: (String) -> Unit
) {
    val colors = listOf(
        "green" to Color(0xFF81C784),
        "yellow" to Color(0xFFFFF176),
        "blue" to Color(0xFF64B5F6),
        "pink" to Color(0xFFF06292),
        "purple" to Color(0xFFBA68C8),
        "grey" to Color(0xFFB0BEC5)
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        colors.forEach { (name, color) ->
            val isSelected = selectedColor == name
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(color)
                    .border(
                        border = BorderStroke(
                            width = if (isSelected) 3.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.2f)
                        ),
                        shape = CircleShape
                    )
                    .clickable { onColorSelected(name) },
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Selecionado",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun PrivacyDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = context.getString(R.string.privacy_title),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = context.getString(R.string.privacy_desc),
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(text = "• " + context.getString(R.string.privacy_bullet1), style = MaterialTheme.typography.bodySmall)
                Text(text = "• " + context.getString(R.string.privacy_bullet2), style = MaterialTheme.typography.bodySmall)
                Text(text = "• " + context.getString(R.string.privacy_bullet3), style = MaterialTheme.typography.bodySmall)
                Text(text = "• " + context.getString(R.string.privacy_bullet4), style = MaterialTheme.typography.bodySmall)
                Text(text = "• " + context.getString(R.string.privacy_bullet5), style = MaterialTheme.typography.bodySmall)
                
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = context.getString(R.string.privacy_footer),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text(context.getString(R.string.close))
            }
        }
    )
}

fun requestOverlayPermission(context: Context) {
    val intent = Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        Uri.parse("package:${context.packageName}")
    ).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK
    }
    context.startActivity(intent)
}

@Composable
fun BentoCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

@Composable
fun HelpDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.AutoMirrored.Filled.HelpOutline, contentDescription = null, tint = Color(0xFF6750A4))
                Spacer(modifier = Modifier.width(12.dp))
                Text("Ajuda e Suporte", style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 450.dp)) {
                item {
                    Text(
                        text = "Manual de Uso Rápido:",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF6750A4)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "1. Ativação: Use o botão roxo principal na tela inicial para ativar/desativar a régua.\n\n" +
                                "2. Movimentação: Arraste a alça lateral (==) para posicionar a régua sobre o texto.\n\n" +
                                "3. Ajustes Rápidos: Toque uma vez na alça para abrir o menu de ajustes (altura, opacidade, modo).\n\n" +
                                "4. Modos de Foco:\n" +
                                "   • Destaque: Uma faixa colorida sobre o texto.\n" +
                                "   • Janela: Escurece a tela e deixa um foco central.\n" +
                                "   • Ultra Foco: Máximo contraste para leitura imersiva.\n\n" +
                                "5. Bloqueio: Toque duas vezes na alça para bloquear a posição e evitar movimentos acidentais.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Text(
                        text = "Suporte via WhatsApp:",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF6750A4)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            try {
                                val url = "https://api.whatsapp.com/send?phone=5592993836812"
                                val intent = Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))
                                context.startActivity(intent)
                            } catch (e: Exception) {
                                Toast.makeText(context, "WhatsApp não instalado", Toast.LENGTH_SHORT).show()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366))
                    ) {
                        Icon(Icons.Default.Chat, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Falar com Desenvolvedor")
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Número: 92 99383-6812",
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar")
            }
        }
    )
}
