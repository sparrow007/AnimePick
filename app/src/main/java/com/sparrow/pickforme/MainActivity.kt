package com.sparrow.pickforme

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import com.sparrow.pickforme.ui.BlobTheme
import com.sparrow.pickforme.ui.BlobTransition
import com.sparrow.pickforme.ui.IntroTheme
import com.sparrow.pickforme.ui.LoopingHeader
import com.sparrow.pickforme.ui.ThemeA
import com.sparrow.pickforme.ui.ThemeB
import com.sparrow.pickforme.demo.PokeFeedScreen
import com.sparrow.pickforme.ui.theme.PickForMeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PickForMeTheme { PokeFeedScreen() } // swap for QuizFlow() to see the first demo
        }
    }
}

private val questions = listOf(
    "Pizza or burger tonight?",
    "Beach or mountains?",
    "Movie or a walk?",
)

/** What the user is looking at. Transition(theme) plays, then lands on [then]. */
private sealed interface Screen {
    data object Quiz : Screen
    data class Transition(val theme: BlobTheme, val then: Screen) : Screen
    data class Result(val theme: BlobTheme, val label: String) : Screen
}

@Composable
fun QuizFlow() {
    var index by remember { mutableIntStateOf(0) }
    var screen by remember { mutableStateOf<Screen>(Screen.Transition(IntroTheme, Screen.Quiz)) }
    var progress by remember { mutableFloatStateOf(0f) }
    var runId by remember { mutableIntStateOf(0) } // restarts the animation on every transition

    fun go(to: Screen) { progress = 0f; runId++; screen = to }

    val current = screen
    val bg = when (current) {
        is Screen.Quiz -> IntroTheme.wipe
        is Screen.Result -> current.theme.wipe
        is Screen.Transition -> current.theme.bg
    }

    Box(Modifier.fillMaxSize().background(bg)) {
        when (current) {
            is Screen.Transition -> key(runId) {
                BlobTransition(
                    theme = current.theme,
                    onProgress = { progress = it },
                    onFinished = { screen = current.then },
                )
            }
            is Screen.Quiz -> QuizScreen(
                question = questions[index],
                onPickA = { go(Screen.Transition(ThemeA, Screen.Result(ThemeA, "You picked A"))) },
                onPickB = { go(Screen.Transition(ThemeB, Screen.Result(ThemeB, "You picked B"))) },
            )
            is Screen.Result -> ResultScreen(
                theme = current.theme,
                label = current.label,
                onNext = {
                    index = (index + 1) % questions.size
                    go(Screen.Transition(IntroTheme, Screen.Quiz))
                },
            )
        }
        ProgressRing(
            progress = if (current is Screen.Transition) progress else 1f,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(16.dp)
                .size(36.dp)
                .clickable { go(Screen.Transition(IntroTheme, Screen.Quiz)) },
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
private fun HeaderScreen(theme: BlobTheme, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        LoopingHeader(theme, Modifier.fillMaxWidth().height(260.dp))
        Column(
            Modifier.fillMaxSize().padding(32.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) { content() }
    }
}

@Composable
private fun PillButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
        contentPadding = PaddingValues(horizontal = 40.dp, vertical = 14.dp),
    ) { Text(text, fontWeight = FontWeight.Bold) }
}

@Composable
fun QuizScreen(question: String, onPickA: () -> Unit, onPickB: () -> Unit) {
    HeaderScreen(IntroTheme) {
        Text(question, color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Black)
        Column(Modifier.padding(top = 32.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PillButton("Option A", onPickA)
            PillButton("Option B", onPickB)
        }
    }
}

@Composable
fun ResultScreen(theme: BlobTheme, label: String, onNext: () -> Unit) {
    HeaderScreen(theme) {
        Text(label, color = Color.White, fontSize = 36.sp, fontWeight = FontWeight.Black)
        Column(Modifier.padding(top = 32.dp)) { PillButton("Next question", onNext) }
    }
}
