package com.example.weatherapplicationbuild

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.background
import androidx.glance.layout.*
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider

class SkyCastWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = context.getSharedPreferences("weather_prefs", Context.MODE_PRIVATE)
        val city = prefs.getString("last_city", "Leipzig") ?: "Leipzig"
        val temp = prefs.getInt("last_temp", 24)
        val high = prefs.getInt("last_high", 26)
        val low = prefs.getInt("last_low", 18)
        val condition = prefs.getString("last_condition", "Sunny") ?: "Sunny"
        val pic = prefs.getString("last_pic", "sunny") ?: "sunny"
        val isCelsius = prefs.getBoolean("is_celsius", true)

        provideContent {
            SkyCastWidgetContent(city, temp, high, low, condition, pic, isCelsius)
        }
    }
}

@Composable
fun SkyCastWidgetContent(city: String, temp: Int, high: Int, low: Int, condition: String, pic: String, isCelsius: Boolean) {
    fun format(t: Int) = if (isCelsius) "$t°C" else "${(t * 9/5) + 32}°F"
    
    val context = LocalContext.current
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_bg))
            .padding(12.dp)
            .clickable(actionStartActivity(android.content.Intent(context, MainActivity::class.java))),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    provider = ImageProvider(getWidgetDrawable(pic)),
                    contentDescription = null,
                    modifier = GlanceModifier.size(40.dp)
                )
                Spacer(modifier = GlanceModifier.width(8.dp))
                Column {
                    Text(
                        text = city,
                        style = TextStyle(
                            color = ColorProvider(Color.White),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = condition,
                        style = TextStyle(
                            color = ColorProvider(Color.White.copy(alpha = 0.7f)),
                            fontSize = 12.sp
                        )
                    )
                }
            }
            
            Spacer(modifier = GlanceModifier.height(12.dp))
            
            Text(
                text = format(temp),
                style = TextStyle(
                    color = ColorProvider(Color.White),
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            
            Row(
                modifier = GlanceModifier.fillMaxWidth().padding(top = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "H: ${format(high)} L: ${format(low)}",
                    style = TextStyle(
                        color = ColorProvider(Color.White.copy(alpha = 0.8f)),
                        fontSize = 14.sp
                    )
                )
            }
        }
    }
}

fun getWidgetDrawable(name: String): Int {
    return when (name) {
        "storm" -> R.drawable.storm
        "rainy" -> R.drawable.rainy
        "windy" -> R.drawable.windy
        "sunny" -> R.drawable.sunny
        "cloudy_sunny" -> R.drawable.cloudy_sunny
        "cloudy" -> R.drawable.cloudy
        else -> R.drawable.sunny
    }
}

class SkyCastWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SkyCastWidget()
}
