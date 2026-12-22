package com.lenspro.camera

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lenspro.camera.data.AppScreen
import com.lenspro.camera.ui.screens.CameraScreen
import com.lenspro.camera.ui.screens.GalleryScreen
import com.lenspro.camera.ui.screens.PhotoEditorScreen
import com.lenspro.camera.ui.screens.SettingsScreen
import com.lenspro.camera.ui.theme.LensColors
import com.lenspro.camera.ui.theme.LensProTheme
import com.lenspro.camera.viewmodel.CameraViewModel

class MainActivity : ComponentActivity() {
    private val viewModel: CameraViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        setContent {
            LensProTheme {
                // Enforce Arabic RTL layout cleanly across the entire app
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    val requiredPermissions = remember {
                        buildList {
                            add(Manifest.permission.CAMERA)
                            add(Manifest.permission.RECORD_AUDIO)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                add(Manifest.permission.READ_MEDIA_IMAGES)
                                add(Manifest.permission.READ_MEDIA_VIDEO)
                            } else {
                                add(Manifest.permission.READ_EXTERNAL_STORAGE)
                                if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
                                    add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                                }
                            }
                        }.toTypedArray()
                    }

                    var hasCameraPerm by remember { mutableStateOf(hasPermission(Manifest.permission.CAMERA)) }
                    var hasAudioPerm by remember { mutableStateOf(hasPermission(Manifest.permission.RECORD_AUDIO)) }

                    val permLauncher = rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.RequestMultiplePermissions()
                    ) { result ->
                        hasCameraPerm = result[Manifest.permission.CAMERA] ?: hasPermission(Manifest.permission.CAMERA)
                        hasAudioPerm = result[Manifest.permission.RECORD_AUDIO] ?: hasPermission(Manifest.permission.RECORD_AUDIO)
                        if (hasCameraPerm) viewModel.refreshGallery()
                    }

                    LaunchedEffect(Unit) {
                        if (!hasCameraPerm) {
                            permLauncher.launch(requiredPermissions)
                        }
                    }

                    val screen by viewModel.currentScreen.collectAsStateWithLifecycle()

                    if (!hasCameraPerm) {
                        PermissionGateScreen(onGrantClick = { permLauncher.launch(requiredPermissions) })
                    } else {
                        when (screen) {
                            AppScreen.CAMERA -> CameraScreen(
                                viewModel = viewModel,
                                hasAudioPermission = hasAudioPerm,
                                onRequestAudioPermission = { permLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO)) }
                            )
                            AppScreen.GALLERY -> GalleryScreen(viewModel = viewModel)
                            AppScreen.EDITOR -> PhotoEditorScreen(viewModel = viewModel)
                            AppScreen.SETTINGS -> SettingsScreen(viewModel = viewModel)
                        }
                    }
                }
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val prefs = viewModel.preferences.value
        if (prefs.volumeButtonShutter &&
            viewModel.currentScreen.value == AppScreen.CAMERA &&
            (keyCode == KeyEvent.KEYCODE_VOLUME_DOWN || keyCode == KeyEvent.KEYCODE_VOLUME_UP)
        ) {
            if (event?.repeatCount == 0) {
                viewModel.onShutterPressed(hasPermission(Manifest.permission.RECORD_AUDIO))
            }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when (viewModel.currentScreen.value) {
            AppScreen.EDITOR -> viewModel.navigateTo(AppScreen.GALLERY)
            AppScreen.GALLERY, AppScreen.SETTINGS -> viewModel.navigateTo(AppScreen.CAMERA)
            AppScreen.CAMERA -> {
                if (viewModel.showFilterTray.value || viewModel.showProDrawer.value) {
                    viewModel.closeDrawers()
                } else {
                    super.onBackPressed()
                }
            }
        }
    }

    private fun hasPermission(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED
    }
}

@Composable
private fun PermissionGateScreen(onGrantClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(LensColors.VoidBlack)
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(88.dp)
                    .clip(CircleShape)
                    .background(LensColors.SurfaceElevated)
                    .border(2.dp, LensColors.Gold, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CameraAlt,
                    contentDescription = "عدسة برو",
                    tint = LensColors.Gold,
                    modifier = Modifier.size(40.dp)
                )
            }
            Spacer(modifier = Modifier.height(22.dp))
            Text(
                text = "مرحباً بك في عدسة برو",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "لتصوير الصور والفيديو بأعلى دقة وتطبيق الفلترات المباشرة، يحتاج التطبيق إلى إذن الوصول للكاميرا والميكروفون والمعرض.",
                color = LensColors.TextSecondary,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                lineHeight = 22.sp
            )
            Spacer(modifier = Modifier.height(28.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(24.dp))
                    .background(LensColors.Gold)
                    .clickable(onClick = onGrantClick)
                    .padding(horizontal = 32.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "منح الأذونات والبدء",
                    color = Color(0xFF140F03),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
