/*
 * SPDX-FileCopyrightText: 2026 Sync Contributors
 *
 * SPDX-License-Identifier: GPL-2.0-only OR GPL-3.0-only OR LicenseRef-KDE-Accepted-GPL
 */

package org.kde.kdeconnect.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Size
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import org.kde.kdeconnect.helpers.QrPairingManager
import org.kde.kdeconnect.helpers.QrPairingPayload
import org.kde.kdeconnect.ui.compose.KdeTheme
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class QrScannerActivity : ComponentActivity() {

    private var hasCameraPermission by mutableStateOf(false)
    private var statusMessage by mutableStateOf("Align the desktop QR code inside the frame")
    private var isConnecting by mutableStateOf(false)
    private var activePayloadId: String? = null
    private var barcodeScanner: BarcodeScanner? = null
    private val isHandlingScan = AtomicBoolean(false)
    private val cameraExecutor = Executors.newSingleThreadExecutor()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasCameraPermission = grants[Manifest.permission.CAMERA] == true
        if (!hasCameraPermission) {
            statusMessage = "Camera permission is required to scan the pairing QR code."
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        hasCameraPermission = ContextCompat.checkSelfPermission(
            this, Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED

        val requiredPerms = buildList {
            add(Manifest.permission.CAMERA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_CONNECT)
                add(Manifest.permission.BLUETOOTH_SCAN)
            }
        }
        val missing = requiredPerms.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        }

        setContent {
            KdeTheme(this) {
                val context = LocalContext.current
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color(0xFF0D1117)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (hasCameraPermission) {
                            AndroidView(
                                factory = { ctx ->
                                    PreviewView(ctx).apply {
                                        scaleType = PreviewView.ScaleType.FILL_CENTER
                                        startCamera(this)
                                    }
                                },
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        // Viewfinder overlay
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(top = 24.dp)
                            ) {
                                Text(
                                    text = "Scan QR to Pair",
                                    color = Color.White,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = statusMessage,
                                    color = Color(0xFFD0D7DE),
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .size(250.dp)
                                    .border(
                                        BorderStroke(3.dp, Color(0xFF49B694)),
                                        RoundedCornerShape(24.dp)
                                    )
                                    .background(Color.Transparent, RoundedCornerShape(24.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isConnecting) {
                                    CircularProgressIndicator(color = Color(0xFF49B694))
                                } else if (!hasCameraPermission) {
                                    Button(
                                        onClick = { permissionLauncher.launch(arrayOf(Manifest.permission.CAMERA)) },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF49B694))
                                    ) {
                                        Text("Grant Camera Permission", color = Color.White)
                                    }
                                }
                            }

                            TextButton(
                                onClick = {
                                    activePayloadId?.let { QrPairingManager.cancelQrPairing(it) }
                                    setResult(RESULT_CANCELED)
                                    finish()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 16.dp)
                            ) {
                                Text("Cancel", color = Color.White, fontSize = 15.sp)
                            }
                        }
                    }
                }
            }
        }
    }

    @OptIn(ExperimentalGetImage::class)
    private fun startCamera(previewView: PreviewView) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            if (isDestroyed || isFinishing) return@addListener
            val cameraProvider = cameraProviderFuture.get()
            val preview = Preview.Builder().build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }

            barcodeScanner?.close()
            val scanner = BarcodeScanning.getClient().also { barcodeScanner = it }
            val analysis = ImageAnalysis.Builder()
                .setTargetResolution(Size(1280, 720))
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()

            analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                val mediaImage = imageProxy.image
                if (mediaImage == null || isHandlingScan.get()) {
                    imageProxy.close()
                    return@setAnalyzer
                }
                val inputImage = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                scanner.process(inputImage)
                    .addOnSuccessListener { barcodes ->
                        for (barcode in barcodes) {
                            if (barcode.valueType == Barcode.TYPE_TEXT || barcode.valueType == Barcode.TYPE_UNKNOWN) {
                                val raw = barcode.rawValue ?: continue
                                val payload = QrPairingPayload.parse(raw)
                                if (payload != null && isHandlingScan.compareAndSet(false, true)) {
                                    onValidPayloadScanned(payload)
                                    break
                                }
                            }
                        }
                    }
                    .addOnCompleteListener {
                        imageProxy.close()
                    }
            }

            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    this,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis
                )
            } catch (e: Exception) {
                statusMessage = "Unable to start camera: ${e.message}"
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun onValidPayloadScanned(payload: QrPairingPayload) {
        activePayloadId = payload.id
        runOnUiThread {
            isConnecting = true
            statusMessage = "Connecting to ${payload.name} (${payload.ip}:${payload.port})..."
        }
        QrPairingManager.initiateQrPairing(applicationContext, payload) { result ->
            activePayloadId = null
            result.onSuccess {
                val data = Intent().putExtra(EXTRA_DEVICE_ID, payload.id)
                setResult(RESULT_OK, data)
                finish()
            }.onFailure { err ->
                val data = Intent().putExtra(EXTRA_ERROR, err.message ?: "Pairing failed")
                setResult(RESULT_CANCELED, data)
                finish()
            }
        }
    }

    override fun onDestroy() {
        activePayloadId?.let { QrPairingManager.cancelQrPairing(it) }
        barcodeScanner?.close()
        barcodeScanner = null
        cameraExecutor.shutdown()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_DEVICE_ID = "extra_qr_device_id"
        const val EXTRA_ERROR = "extra_qr_error"
    }
}
