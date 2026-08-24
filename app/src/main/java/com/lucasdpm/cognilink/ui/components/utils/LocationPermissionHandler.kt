package com.lucasdpm.cognilink.ui.components.utils

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import com.lucasdpm.cognilink.ui.theme.White

@Composable
fun LocationPermissionHandler(
    onPermissionsGranted: () -> Unit,
    onPermissionsDenied: () -> Unit
) {
    val context = LocalContext.current
    var showBackgroundRationale by remember { mutableStateOf(false) }

    val backgroundPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            onPermissionsGranted()
        } else {
            onPermissionsDenied()
        }
    }

    val foregroundPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false

        if (fineGranted || coarseGranted) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                // Necessário solicitar localização em segundo plano separadamente
                showBackgroundRationale = true
            } else {
                onPermissionsGranted()
            }
        } else {
            onPermissionsDenied()
        }
    }

    LaunchedEffect(Unit) {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasNotifications = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else true
        
        val hasBackground = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED
        } else true

        val permissionsToRequest = mutableListOf<String>()
        if (!hasFine) {
            permissionsToRequest.add(Manifest.permission.ACCESS_FINE_LOCATION)
            permissionsToRequest.add(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
        if (!hasNotifications && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissionsToRequest.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        if (permissionsToRequest.isNotEmpty()) {
            foregroundPermissionLauncher.launch(permissionsToRequest.toTypedArray())
        } else if (!hasBackground && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            showBackgroundRationale = true
        } else {
            onPermissionsGranted()
        }
    }

    if (showBackgroundRationale) {
        AlertDialog(
            onDismissRequest = { 
                showBackgroundRationale = false
                onPermissionsDenied()
            },
            title = { Text("Localização em Segundo Plano") },
            text = { 
                Text("Para que o CogniLink possa detectar automaticamente quando você chega em um local de estudo, é necessário permitir o acesso à localização 'O tempo todo' nas configurações.")
            },
            confirmButton = {
                TextButton(onClick = {
                    showBackgroundRationale = false
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        backgroundPermissionLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                    }
                }) {
                    Text("CONFIGURAR")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showBackgroundRationale = false
                    onPermissionsDenied()
                }) {
                    Text("AGORA NÃO")
                }
            },
            containerColor = White
        )
    }
}
