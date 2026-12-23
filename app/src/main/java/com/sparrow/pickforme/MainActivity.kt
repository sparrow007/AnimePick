package com.sparrow.pickforme

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sparrow.pickforme.ui.BlobGreen
import com.sparrow.pickforme.ui.BlobTransition
import com.sparrow.pickforme.ui.theme.PickForMeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PickForMeTheme { QuizFlow() }
        }
    }
}

private val questions = listOf(
    "Pizza or burger tonight?",
    "Beach or mountains?",
    "Movie or a walk?",
)

@Composable
fun QuizFlow() {
    var index by remember { mutableIntStateOf(0) }
    var transitioning by remember { mutableStateOf(true) } // plays before every quiz
    var progress by remember { mutableFloatStateOf(0f) }

    Box(Modifier.fillMaxSize().background(BlobGreen)) {
        if (!transitioning) {
            QuizScreen(
                question = questions[index],
                onPick = {
                    index = (index + 1) % questions.size
                    progress = 0f
                    transitioning = true
                },
            )
        } else {
            // key(index) restarts the animation for each quiz
            androidx.compose.runtime.key(index) {
                BlobTransition(
                    onProgress = { progress = it },
                    onFinished = { transitioning = false },
                )
            }
        }
        ProgressRing(
            progress = if (transitioning) progress else 1f,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(16.dp)
                .size(36.dp)
                .clickable { progress = 0f; transitioning = true },
        )
    }
}

/** Ring in the top-right that fills in sync with the transition. Tap to replay. */
@Composable
fun ProgressRing(progress: Float, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val w = 4.dp.toPx()
        val inset = w / 2
        val arcSize = Size(size.width - w, size.height - w)
        drawArc(Color.White.copy(alpha = 0.3f), 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(w))
        drawArc(
            Color.White, -90f, 360f * progress, false, Offset(inset, inset), arcSize,
            style = Stroke(w, cap = StrokeCap.Round),
        )
    }
}

@Composable
fun QuizScreen(question: String, onPick: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(question, color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Black)
        Column(Modifier.padding(top = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            listOf("Option A", "Option B").forEach {
                Button(
                    onClick = onPick,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                    contentPadding = PaddingValues(horizontal = 40.dp, vertical = 14.dp),
                ) { Text(it, fontWeight = FontWeight.Bold) }
            }
        }
    }
}
