package ru.vectorstudio.pro

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                VectorEditor()
            }
        }
    }
}

data class Stroke(
    val points: List<Offset>,
    val color: Color,
    val width: Float
)

@Composable
fun VectorEditor() {
    var strokes by remember { mutableStateOf(listOf<Stroke>()) }
    var currentPoints by remember { mutableStateOf(listOf<Offset>()) }
    var selectedColor by remember { mutableStateOf(Color.Black) }

    val colors = listOf(
        Color.Black,
        Color.Red,
        Color.Blue,
        Color.Green,
        Color(0xFFFF9800),
        Color.Magenta
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF1F1F1))
            .padding(12.dp)
    ) {
        Text(
            text = "VECTOR STUDIO PRO",
            style = MaterialTheme.typography.titleLarge
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            colors.forEach { color ->
                Surface(
                    modifier = Modifier
                        .size(36.dp),
                    shape = CircleShape,
                    color = color,
                    onClick = { selectedColor = color }
                ) {}
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = {
                if (strokes.isNotEmpty()) {
                    strokes = strokes.dropLast(1)
                }
            }) {
                Text("Отменить")
            }

            Button(onClick = {
                strokes = emptyList()
                currentPoints = emptyList()
            }) {
                Text("Очистить")
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .background(Color.White)
                .pointerInput(selectedColor, strokes) {
                    detectDragGestures(
                        onDragStart = { offset ->
                            currentPoints = listOf(offset)
                        },
                        onDrag = { change, _ ->
                            currentPoints =
                                currentPoints + change.position
                        },
                        onDragEnd = {
                            if (currentPoints.size > 1) {
                                strokes = strokes + Stroke(
                                    currentPoints,
                                    selectedColor,
                                    6f
                                )
                            }
                            currentPoints = emptyList()
                        }
                    )
                }
        ) {
            strokes.forEach { stroke ->
                for (i in 0 until stroke.points.lastIndex) {
                    drawLine(
                        color = stroke.color,
                        start = stroke.points[i],
                        end = stroke.points[i + 1],
                        strokeWidth = stroke.width,
                        cap = StrokeCap.Round
                    )
                }
            }

            for (i in 0 until currentPoints.lastIndex) {
                drawLine(
                    color = selectedColor,
                    start = currentPoints[i],
                    end = currentPoints[i + 1],
                    strokeWidth = 6f,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}
