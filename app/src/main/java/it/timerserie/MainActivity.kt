package it.timerserie

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.wear.compose.foundation.lazy.ScalingLazyColumn
import androidx.wear.compose.material.Button
import androidx.wear.compose.material.ButtonDefaults
import androidx.wear.compose.material.MaterialTheme
import androidx.wear.compose.material.Text

private val C_PREP = Color(0xFF424242)
private val C_SERIE = Color(0xFF1B8A3A)
private val C_RIPOSO = Color(0xFFC77800)
private val C_FINE = Color(0xFF1565C0)
private val C_GRAY = Color(0xFF8FA9B0)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Engine.init(this)
        setContent {
            val launcher = rememberLauncherForActivityResult(
                ActivityResultContracts.RequestPermission()
            ) { ok -> if (ok) Hr.start(applicationContext) }

            LaunchedEffect(Unit) {
                if (checkSelfPermission(Manifest.permission.BODY_SENSORS) ==
                    PackageManager.PERMISSION_GRANTED
                ) {
                    Hr.start(applicationContext)
                } else {
                    launcher.launch(Manifest.permission.BODY_SENSORS)
                }
            }

            val running = Engine.view == "run"
            LaunchedEffect(running) {
                if (running) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }

            MaterialTheme {
                if (running) RunScreen() else CfgScreen(onExit = { finish() })
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        if (Engine.view != "run") Hr.stop()
    }
}

@Composable
fun CfgScreen(onExit: () -> Unit) {
    ScalingLazyColumn(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item { Text("TIMER SERIE", color = C_GRAY, fontSize = 12.sp) }
        for (f in FIELDS) {
            item { FieldRow(f) }
        }
        item {
            Button(
                onClick = { Engine.nextStep() },
                colors = ButtonDefaults.secondaryButtonColors(),
                modifier = Modifier.height(36.dp)
            ) { Text("passo x${Engine.STEPS[Engine.stepIdx]}", fontSize = 12.sp) }
        }
        item { Button(onClick = { Engine.startRun() }) { Text("AVVIA") } }
        item {
            Button(
                onClick = onExit,
                colors = ButtonDefaults.secondaryButtonColors()
            ) { Text("ESCI") }
        }
    }
}

@Composable
private fun FieldRow(f: Field) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Button(
            onClick = { Engine.change(f, -1) },
            colors = ButtonDefaults.secondaryButtonColors(),
            modifier = Modifier.size(38.dp)
        ) { Text("−", fontSize = 18.sp) }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(f.label, color = C_GRAY, fontSize = 10.sp)
            Text(Engine.rowText(f), fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
        Button(
            onClick = { Engine.change(f, +1) },
            colors = ButtonDefaults.secondaryButtonColors(),
            modifier = Modifier.size(38.dp)
        ) { Text("+", fontSize = 18.sp) }
    }
}

@Composable
fun RunScreen() {
    val bg = when {
        Engine.finished -> C_FINE
        Engine.phaseType == "prep" -> C_PREP
        Engine.phaseType == "riposo" -> C_RIPOSO
        else -> C_SERIE
    }
    val hrColor = when (Engine.hrLevel) {
        1 -> Color(0xFFFFEB3B)
        2 -> Color(0xFFFF5252)
        3 -> Color(0xFF80D8FF)
        else -> Color.White
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 20.dp)
        ) {
            Text(Engine.title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
            Text(
                "${Engine.secLeft}",
                fontSize = 52.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            if (Engine.nextText.isNotEmpty()) {
                Text(Engine.nextText, fontSize = 12.sp, color = Color.White)
            }
            Text(Engine.hrText, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = hrColor)
            Row(
                modifier = Modifier.padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Button(
                    onClick = { Engine.togglePause() },
                    colors = ButtonDefaults.secondaryButtonColors(),
                    modifier = Modifier
                        .height(36.dp)
                        .width(76.dp)
                ) { Text(if (Engine.paused) "VAI" else "PAUSA", fontSize = 11.sp) }
                Button(
                    onClick = { Engine.stopRun() },
                    colors = ButtonDefaults.secondaryButtonColors(),
                    modifier = Modifier
                        .height(36.dp)
                        .width(76.dp)
                ) { Text("STOP", fontSize = 11.sp) }
            }
        }
    }
}
