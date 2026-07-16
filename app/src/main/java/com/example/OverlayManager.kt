package com.example

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.os.Bundle
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

class OverlayManager(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onPositionChanged: (Float) -> Unit,
    private val onQuickSettingsAction: (String) -> Unit
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    // Views
    private var rulerView: ComposeView? = null
    private var handleView: ComposeView? = null
    private var quickSettingsView: ComposeView? = null

    // Lifecycle owners for Compose
    private var rulerLifecycleOwner: CustomLifecycleOwner? = null
    private var handleLifecycleOwner: CustomLifecycleOwner? = null
    private var quickSettingsLifecycleOwner: CustomLifecycleOwner? = null

    // Layout Params
    private var rulerParams: WindowManager.LayoutParams? = null
    private var handleParams: WindowManager.LayoutParams? = null
    private var quickSettingsParams: WindowManager.LayoutParams? = null

    // Current State
    private var config: OverlayConfig? = null
    private var isHidden = false
    private var showQuickSettings = false
    private var isDragging = false

    // Position Y of the top of the ruler
    private var currentRulerY = 250f

    private val handleWidthPx: Int
    private val handleHeightPx: Int

    init {
        val density = context.resources.displayMetrics.density
        handleWidthPx = (52 * density).toInt()
        handleHeightPx = (72 * density).toInt()
    }

    fun updateConfig(newConfig: OverlayConfig, hidden: Boolean) {
        val oldConfig = config
        config = newConfig
        isHidden = hidden

        // If Y is not initialized, center it on the screen
        if (newConfig.positionY < 0) {
            val screenHeight = context.resources.displayMetrics.heightPixels
            currentRulerY = (screenHeight / 2f) - (newConfig.height * context.resources.displayMetrics.density / 2f)
            onPositionChanged(currentRulerY)
        } else {
            currentRulerY = newConfig.positionY
        }

        if (rulerView == null) {
            createRulerView()
            createHandleView()
        } else {
            // Update layouts and renderers
            updateRulerLayout()
            updateHandleLayout()
            rulerView?.setContent { RulerContent() }
            handleView?.setContent { HandleContent() }
        }

        if (showQuickSettings) {
            if (quickSettingsView == null) {
                createQuickSettingsView()
            } else {
                updateQuickSettingsLayout()
                quickSettingsView?.setContent { QuickSettingsContent() }
            }
        } else {
            removeQuickSettingsView()
        }
    }

    private fun createRulerView() {
        rulerLifecycleOwner = CustomLifecycleOwner().apply { onCreate() }
        
        rulerParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or 
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or 
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or 
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

        rulerView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(rulerLifecycleOwner)
            setViewTreeSavedStateRegistryOwner(rulerLifecycleOwner)
            setContent { RulerContent() }
        }

        try {
            windowManager.addView(rulerView, rulerParams)
            rulerLifecycleOwner?.onResume()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun createHandleView() {
        handleLifecycleOwner = CustomLifecycleOwner().apply { onCreate() }

        val initialHandleY = calculateHandleY()

        handleParams = WindowManager.LayoutParams(
            handleWidthPx,
            handleHeightPx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or 
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or 
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = calculateHandleX()
            y = initialHandleY.toInt()
        }

        handleView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(handleLifecycleOwner)
            setViewTreeSavedStateRegistryOwner(handleLifecycleOwner)
            setContent { HandleContent() }
        }

        setupDragAndGestures()

        try {
            windowManager.addView(handleView, handleParams)
            handleLifecycleOwner?.onResume()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun setupDragAndGestures() {
        val view = handleView ?: return
        
        val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
            override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
                if (!isHidden) {
                    showQuickSettings = !showQuickSettings
                    if (showQuickSettings) {
                        createQuickSettingsView()
                    } else {
                        removeQuickSettingsView()
                    }
                    handleView?.setContent { HandleContent() }
                }
                return true
            }

            override fun onDoubleTap(e: MotionEvent): Boolean {
                onQuickSettingsAction("toggle_lock")
                return true
            }

            override fun onLongPress(e: MotionEvent) {
                onQuickSettingsAction("hide")
            }
        })

        var initialTouchY = 0f
        var initialParamsY = 0

        view.setOnTouchListener { _, event ->
            gestureDetector.onTouchEvent(event)
            
            val isLocked = config?.positionLocked ?: false

            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialTouchY = event.rawY
                    initialParamsY = handleParams?.y ?: 0
                    isDragging = true
                    handleView?.setContent { HandleContent() }
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    if (!isLocked) {
                        val deltaY = event.rawY - initialTouchY
                        val newHandleY = initialParamsY + deltaY
                        
                        // Limit within safe bounds
                        val metrics = context.resources.displayMetrics
                        val screenHeight = metrics.heightPixels
                        val density = metrics.density
                        val minY = 40 * density
                        val maxY = screenHeight - handleHeightPx - (40 * density)

                        val clampedHandleY = newHandleY.coerceIn(minY, maxY)
                        
                        handleParams?.let { params ->
                            params.y = clampedHandleY.toInt()
                            try {
                                windowManager.updateViewLayout(handleView, params)
                            } catch (e: Exception) {
                                e.printStackTrace()
                            }
                        }

                        // Update ruler position accordingly
                        val rulerHeightPx = (config?.height ?: 80) * density
                        currentRulerY = clampedHandleY + (handleHeightPx / 2f) - (rulerHeightPx / 2f)
                        
                        updateRulerLayout()
                        rulerView?.setContent { RulerContent() }
                        onPositionChanged(currentRulerY)
                        
                        if (showQuickSettings) {
                            updateQuickSettingsLayout()
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    isDragging = false
                    handleView?.setContent { HandleContent() }
                    true
                }
                else -> false
            }
        }
    }

    private fun createQuickSettingsView() {
        if (quickSettingsView != null) return

        quickSettingsLifecycleOwner = CustomLifecycleOwner().apply { onCreate() }

        quickSettingsParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                    WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
        }

        updateQuickSettingsLayout()

        quickSettingsView = ComposeView(context).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnDetachedFromWindow)
            setViewTreeLifecycleOwner(quickSettingsLifecycleOwner)
            setViewTreeSavedStateRegistryOwner(quickSettingsLifecycleOwner)
            setContent { QuickSettingsContent() }
            
            // Handle clicking outside to dismiss
            setOnTouchListener { _, event ->
                if (event.action == MotionEvent.ACTION_OUTSIDE) {
                    removeQuickSettingsView()
                    handleView?.setContent { HandleContent() }
                    true
                } else {
                    false
                }
            }
        }

        try {
            windowManager.addView(quickSettingsView, quickSettingsParams)
            quickSettingsLifecycleOwner?.onResume()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun removeQuickSettingsView() {
        quickSettingsView?.let { view ->
            try {
                windowManager.removeView(view)
                quickSettingsLifecycleOwner?.onDestroy()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        quickSettingsView = null
        quickSettingsLifecycleOwner = null
        quickSettingsParams = null
        showQuickSettings = false
    }

    private fun updateRulerLayout() {
        // Since ruler is MATCH_PARENT/MATCH_PARENT, layout params don't change, but we redraw
    }

    private fun updateHandleLayout() {
        val params = handleParams ?: return
        params.x = calculateHandleX()
        params.y = calculateHandleY().toInt()
        try {
            windowManager.updateViewLayout(handleView, params)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun updateQuickSettingsLayout() {
        val params = quickSettingsParams ?: return
        val density = context.resources.displayMetrics.density
        val screenWidth = context.resources.displayMetrics.widthPixels
        
        val isLeft = config?.handlePosition == "left"
        val handleX = calculateHandleX()
        val handleY = calculateHandleY()

        // Place quick settings next to the handle
        if (isLeft) {
            params.x = (handleX + handleWidthPx + (4 * density)).toInt()
        } else {
            // Roughly 220dp width
            val panelWidthPx = (230 * density).toInt()
            params.x = (handleX - panelWidthPx - (4 * density)).toInt()
        }
        
        // Centered vertically with the handle
        params.y = (handleY + (handleHeightPx / 2f) - (140 * density)).toInt().coerceAtLeast((40 * density).toInt())

        try {
            quickSettingsView?.let { windowManager.updateViewLayout(it, params) }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun calculateHandleX(): Int {
        val screenWidth = context.resources.displayMetrics.widthPixels
        val isLeft = config?.handlePosition == "left"
        return if (isLeft) 0 else screenWidth - handleWidthPx
    }

    private fun calculateHandleY(): Float {
        val density = context.resources.displayMetrics.density
        val rulerHeightPx = (config?.height ?: 80) * density
        return currentRulerY + (rulerHeightPx / 2f) - (handleHeightPx / 2f)
    }

    private fun getRulerColor(): Color {
        val colorName = config?.colorName ?: "yellow"
        val transparency = config?.transparency ?: 0.35f
        val colorVal = when (colorName) {
            "green" -> 0xFF81C784
            "yellow" -> 0xFFFFF176
            "blue" -> 0xFF64B5F6
            "pink" -> 0xFFF06292
            "purple" -> 0xFFBA68C8
            "grey" -> 0xFFB0BEC5
            else -> 0xFFFFF176
        }
        return Color(colorVal).copy(alpha = transparency)
    }

    @Composable
    private fun RulerContent() {
        val safeConfig = config ?: return
        if (isHidden) return

        val density = context.resources.displayMetrics.density
        val screenHeight = context.resources.displayMetrics.heightPixels / density
        val rulerHeightDp = safeConfig.height.dp
        val rulerYDp = (currentRulerY / density).dp
        val cornerRadiusDp = safeConfig.cornerRadius.dp

        val color = getRulerColor()
        val borderModifier = if (safeConfig.borderContrast) {
            Modifier.border(1.dp, Color.Black.copy(alpha = 0.5f), RoundedCornerShape(cornerRadiusDp))
        } else {
            Modifier
        }

        Box(modifier = Modifier.fillMaxSize()) {
            when (safeConfig.mode) {
                0 -> {
                    // Highlight Mode: One horizontal band
                    Box(
                        modifier = Modifier
                            .offset(y = rulerYDp)
                            .fillMaxWidth()
                            .height(rulerHeightDp)
                            .padding(horizontal = 4.dp)
                            .shadow(2.dp, RoundedCornerShape(cornerRadiusDp))
                            .clip(RoundedCornerShape(cornerRadiusDp))
                            .background(color)
                            .then(borderModifier)
                    )
                }
                1, 2 -> {
                    // Focus Window / Ultra Focus Mode: Top dark mask, bottom dark mask, central transparent reading area
                    // Mode 2 (Ultra Focus) has higher fixed dimming
                    val dimAlpha = if (safeConfig.mode == 2) 0.85f else safeConfig.dimIntensity
                    val dimColor = Color.Black.copy(alpha = dimAlpha)
                    
                    Column(modifier = Modifier.fillMaxSize()) {
                        // Top mask
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(rulerYDp)
                                .background(dimColor)
                        )
                        
                        // Center Focus window
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(rulerHeightDp)
                                .background(Color.Transparent)
                                .then(
                                    if (safeConfig.borderContrast || safeConfig.mode == 2) {
                                        Modifier.border(
                                            width = if (safeConfig.mode == 2) 2.dp else 1.dp,
                                            color = if (safeConfig.mode == 2) color.copy(alpha = 0.8f) else Color.White.copy(alpha = 0.6f),
                                            shape = RoundedCornerShape(0.dp)
                                        )
                                    } else {
                                        Modifier
                                    }
                                )
                        )
                        
                        // Bottom mask
                        val bottomMaskHeight = (screenHeight - (currentRulerY / density) - safeConfig.height).coerceAtLeast(0f)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(bottomMaskHeight.dp)
                                .background(dimColor)
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun HandleContent() {
        val safeConfig = config ?: return
        val isLocked = safeConfig.positionLocked
        val isLeft = safeConfig.handlePosition == "left"

        val shape = if (isLeft) {
            RoundedCornerShape(topEnd = 16.dp, bottomEnd = 16.dp)
        } else {
            RoundedCornerShape(topStart = 16.dp, bottomStart = 16.dp)
        }

        // Animated scale on drag
        val scale by animateFloatAsState(targetValue = if (isDragging) 1.1f else 1.0f)
        val handleColor = when (safeConfig.colorName) {
            "green" -> Color(0xFF2E7D32)
            "yellow" -> Color(0xFFFBC02D)
            "blue" -> Color(0xFF1565C0)
            "pink" -> Color(0xFFC2185B)
            "purple" -> Color(0xFF7B1FA2)
            "grey" -> Color(0xFF37474F)
            else -> Color(0xFFFBC02D)
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .shadow(if (isDragging) 6.dp else 3.dp, shape)
                .clip(shape)
                .background(if (isHidden) Color.Gray.copy(alpha = 0.7f) else handleColor)
                .padding(4.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Drag lines
                Icon(
                    imageVector = if (isLocked) Icons.Default.Lock else Icons.Default.DragHandle,
                    contentDescription = "Handle",
                    tint = Color.White,
                    modifier = Modifier.size(24.dp)
                )
                
                if (showQuickSettings) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .background(Color.White, CircleShape)
                    )
                }
            }
        }
    }

    @Composable
    private fun QuickSettingsContent() {
        val safeConfig = config ?: return

        Card(
            modifier = Modifier
                .width(220.dp)
                .shadow(8.dp, RoundedCornerShape(12.dp)),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            ),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(8.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = context.getString(R.string.quick_settings),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                    
                    IconButton(
                        onClick = { 
                            removeQuickSettingsView()
                            handleView?.setContent { HandleContent() }
                        },
                        modifier = Modifier.size(24.dp)
                    ) {
                        Icon(
                            Icons.Default.Close, 
                            contentDescription = "Fechar",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f))

                // Mode and Lock actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    val modeIcon = when (safeConfig.mode) {
                        0 -> Icons.Default.Fullscreen
                        1 -> Icons.Default.ViewAgenda
                        else -> Icons.Default.FilterCenterFocus
                    }
                    val modeTooltip = when (safeConfig.mode) {
                        0 -> "Destaque"
                        1 -> "Janela"
                        else -> "Ultra Foco"
                    }
                    
                    QuickActionButton(
                        icon = modeIcon,
                        tooltip = modeTooltip,
                        onClick = { 
                            onQuickSettingsAction("toggle_mode")
                            removeQuickSettingsView()
                            handleView?.setContent { HandleContent() }
                        }
                    )
                    
                    QuickActionButton(
                        icon = if (safeConfig.positionLocked) Icons.Default.Lock else Icons.Default.LockOpen,
                        tooltip = "Bloquear",
                        isSelected = safeConfig.positionLocked,
                        onClick = { onQuickSettingsAction("toggle_lock") }
                    )

                    QuickActionButton(
                        icon = Icons.Default.VisibilityOff,
                        tooltip = "Ocultar",
                        onClick = { 
                            onQuickSettingsAction("hide")
                            removeQuickSettingsView()
                            handleView?.setContent { HandleContent() }
                        }
                    )
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.1f))

                // Height Adjustment
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Altura",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = { onQuickSettingsAction("height_down") },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.Remove, "Diminuir Altura", modifier = Modifier.size(16.dp))
                        }
                        Text(
                            text = "${safeConfig.height}dp",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        IconButton(
                            onClick = { onQuickSettingsAction("height_up") },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.Add, "Aumentar Altura", modifier = Modifier.size(16.dp))
                        }
                    }
                }

                // Opacity Adjustment
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Opacidade",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(
                            onClick = { onQuickSettingsAction("opacity_down") },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.Remove, "Diminuir Opacidade", modifier = Modifier.size(16.dp))
                        }
                        Text(
                            text = "${(safeConfig.transparency * 100).toInt()}%",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        IconButton(
                            onClick = { onQuickSettingsAction("opacity_up") },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Default.Add, "Aumentar Opacidade", modifier = Modifier.size(16.dp))
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f))

                // Stop action
                Button(
                    onClick = { onQuickSettingsAction("stop") },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(36.dp),
                    contentPadding = PaddingValues(0.dp)
                ) {
                    Icon(Icons.Default.PowerSettingsNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Desativar Régua", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }

    @Composable
    private fun QuickActionButton(
        icon: ImageVector,
        tooltip: String,
        isSelected: Boolean = false,
        onClick: () -> Unit
    ) {
        val containerColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondaryContainer
        val contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSecondaryContainer

        FilledIconButton(
            onClick = onClick,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = containerColor,
                contentColor = contentColor
            ),
            modifier = Modifier.size(40.dp)
        ) {
            Icon(icon, contentDescription = tooltip, modifier = Modifier.size(20.dp))
        }
    }

    fun destroy() {
        removeQuickSettingsView()
        rulerView?.let { view ->
            try {
                windowManager.removeView(view)
                rulerLifecycleOwner?.onDestroy()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        handleView?.let { view ->
            try {
                windowManager.removeView(view)
                handleLifecycleOwner?.onDestroy()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        rulerView = null
        handleView = null
        rulerLifecycleOwner = null
        handleLifecycleOwner = null
    }

    // A custom simple lifecycle owner to fulfill Jetpack Compose's requirement for floating window rendering
    private class CustomLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner {
        private val lifecycleRegistry = LifecycleRegistry(this)
        private val savedStateRegistryController = SavedStateRegistryController.create(this)

        fun onCreate() {
            savedStateRegistryController.performRestore(null)
            lifecycleRegistry.currentState = Lifecycle.State.CREATED
        }

        fun onResume() {
            lifecycleRegistry.currentState = Lifecycle.State.RESUMED
        }

        fun onDestroy() {
            lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        }

        override val lifecycle: Lifecycle = lifecycleRegistry
        override val savedStateRegistry: SavedStateRegistry = savedStateRegistryController.savedStateRegistry
    }
}
