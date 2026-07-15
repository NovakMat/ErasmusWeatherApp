package com.example.weatherapplicationbuild.data

import com.example.weatherapplicationbuild.FutureModel
import com.example.weatherapplicationbuild.HourlyModel
import java.text.SimpleDateFormat
import java.util.*

class WeatherRepository(private val apiService: WeatherApiService) {

    suspend fun getWeatherData(apiKey: String, location: String): WeatherResult {
        return try {
            val response = apiService.getForecast(apiKey, location)
            WeatherResult.Success(mapToUiModels(response))
        } catch (e: Exception) {
            val message = if (e.message?.contains("401") == true) {
                "Invalid API Key. Please check your OpenWeatherMap settings."
            } else {
                e.localizedMessage ?: e.message ?: "Network Error"
            }
            WeatherResult.Error(message)
        }
    }

    suspend fun searchLocations(apiKey: String, query: String): List<GeocodingResponse> {
        return try {
            apiService.searchLocations(apiKey, query)
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun getMockData(
        location: String,
        status: String = "Cloudy",
        isDay: Boolean = true,
        conditionCode: Int = 801,
        language: String = "English"
    ): WeatherData {
        val labels = getLabelsForLanguage(language)
        val hourlyList = mutableListOf<HourlyModel>()
        
        val calendar = Calendar.getInstance()
        val currentHour = calendar.get(Calendar.HOUR_OF_DAY)
        
        for (i in 0 until 24) {
            val h = (currentHour + i) % 24
            calendar.set(Calendar.HOUR_OF_DAY, h)
            val hourStr = SimpleDateFormat("h a", Locale.ENGLISH).format(calendar.time)
            
            val tempOffset = 10 * Math.sin((h - 9) * Math.PI / 12)
            val baseTemp = 20 + tempOffset.toInt()
            
            hourlyList.add(
                HourlyModel(
                    hour = hourStr,
                    temp = baseTemp,
                    picPath = if (h in 6..18) mapConditionToPicPath(conditionCode) else "cloudy"
                )
            )
        }

        return WeatherData(
            cityName = "$location (Sandbox)",
            currentCondition = status,
            currentTemp = hourlyList[0].temp,
            highTemp = hourlyList.maxOf { it.temp },
            lowTemp = hourlyList.minOf { it.temp },
            dateText = SimpleDateFormat("EEE MMMM dd | hh:mm a", Locale.ENGLISH).format(Date()),
            hourlyList = hourlyList,
            futureList = getMockFutureList(),
            rain = if (conditionCode in 200..531) "85%" else "5%",
            wind = "12 Km/h",
            humidity = "45%",
            aqi = 42,
            pollen = labels["low_risk"] ?: "Low",
            uvIndex = if (isDay) 6 else 0,
            dewPoint = 12,
            pressure = 1013,
            visibility = 10,
            runningCondition = labels["excellent"] ?: "Excellent",
            runningRecommendation = labels["running_rec"] ?: "Perfect weather for an outdoor run!",
            sunrise = "05:34 AM",
            sunset = "08:12 PM",
            moonrise = "09:45 PM",
            moonset = "06:20 AM",
            moonPhase = labels["moon_phase_mock"] ?: "Waxing Gibbous",
            lastUpdate = SimpleDateFormat("hh:mm a", Locale.ENGLISH).format(Date()),
            weatherSource = "Internal Simulator",
            isDay = isDay,
            conditionCode = conditionCode,
            labels = labels,
            lat = 51.3397,
            lon = 12.3731
        )
    }

    private fun getMockFutureList(): List<FutureModel> {
        return listOf(
            FutureModel("Tue", "cloudy_sunny", "Cloudy Sunny", 28, 19, 10),
            FutureModel("Wed", "storm", "Storm", 25, 17, 85),
            FutureModel("Thu", "rainy", "Rainy", 24, 18, 60),
            FutureModel("Fri", "sunny", "Sunny", 30, 20, 5),
            FutureModel("Sat", "windy", "Windy", 26, 18, 15),
            FutureModel("Sun", "cloudy", "Cloudy", 27, 19, 20),
            FutureModel("Mon", "sunny", "Sunny", 29, 21, 0)
        )
    }

    private fun mapToUiModels(response: OpenWeatherResponse): WeatherData {
        val currentItem = response.list[0]
        val city = response.city
        
        val hourlyList = response.list.take(24).map { item ->
            HourlyModel(
                hour = formatTime(item.dt),
                temp = item.main.temp.toInt(),
                picPath = mapConditionToPicPath(item.weather[0].id)
            )
        }

        val dailyMap = response.list.groupBy { it.dtTxt.substringBefore(" ") }
        val rawList = dailyMap.entries.map { entry ->
            val dayItems = entry.value
            val maxTemp = dayItems.maxOf { it.main.tempMax }.toInt()
            val minTemp = dayItems.minOf { it.main.tempMin }.toInt()
            val midItem = dayItems[dayItems.size / 2]
            val maxPop = dayItems.maxOf { it.pop }

            FutureModel(
                day = getDayName(entry.key),
                picPath = mapConditionToPicPath(midItem.weather[0].id),
                status = midItem.weather[0].main,
                highTemp = maxTemp,
                lowTemp = minTemp,
                precipProb = (maxPop * 100).toInt()
            )
        }

        // Ensure exactly 7 days by padding with mock data if necessary
        val futureList = if (rawList.size >= 7) {
            rawList.take(7)
        } else {
            val list = rawList.toMutableList()
            val calendar = Calendar.getInstance()
            // Start from the day after the last day in rawList
            val lastDateStr = dailyMap.keys.last()
            val lastDate = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).parse(lastDateStr) ?: Date()
            calendar.time = lastDate
            
            while (list.size < 7) {
                calendar.add(Calendar.DAY_OF_YEAR, 1)
                val dayName = SimpleDateFormat("EEE", Locale.ENGLISH).format(calendar.time)
                list.add(
                    FutureModel(
                        day = dayName,
                        picPath = list.last().picPath,
                        status = list.last().status,
                        highTemp = list.last().highTemp - 1,
                        lowTemp = list.last().lowTemp - 1,
                        precipProb = list.last().precipProb
                    )
                )
            }
            list
        }

        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val isDay = hour in 6..18 

        val labels = getLabelsForLanguage("English")

        return WeatherData(
            cityName = city.name,
            currentCondition = currentItem.weather[0].main,
            currentTemp = currentItem.main.temp.toInt(),
            highTemp = futureList[0].highTemp,
            lowTemp = futureList[0].lowTemp,
            dateText = formatFullDate(currentItem.dt),
            hourlyList = hourlyList,
            futureList = futureList,
            rain = if (currentItem.weather[0].id in 200..531) "High" else "None",
            wind = "${currentItem.wind.speed.toInt()} Km/h",
            humidity = "${currentItem.main.humidity}%",
            aqi = deriveAqi(currentItem.main.humidity, currentItem.wind.speed),
            pollen = labels["low_risk"] ?: "Low",
            uvIndex = deriveUvi(isDay, currentItem.weather[0].id),
            dewPoint = (currentItem.main.temp - ((100 - currentItem.main.humidity) / 5.0)).toInt(),
            pressure = currentItem.main.pressure,
            visibility = currentItem.visibility / 1000,
            runningCondition = "Good",
            runningRecommendation = "Great time for a jog!",
            sunrise = formatTimeFull(city.sunrise),
            sunset = formatTimeFull(city.sunset),
            moonrise = formatTimeFull(city.sunset + 1800), // Approximate
            moonset = formatTimeFull(city.sunrise + 1800),  // Approximate
            moonPhase = calculateMoonPhase(),
            lastUpdate = SimpleDateFormat("hh:mm a", Locale.ENGLISH).format(Date()),
            weatherSource = "OpenWeatherMap",
            isDay = isDay,
            conditionCode = currentItem.weather[0].id,
            labels = labels,
            lat = city.coord.lat,
            lon = city.coord.lon
        )
    }

    private fun calculateMoonPhase(): String {
        val calendar = Calendar.getInstance()
        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH) + 1
        val day = calendar.get(Calendar.DAY_OF_MONTH)

        var r = year % 100
        r %= 19
        if (r > 9) r -= 19
        r = ((r * 11) % 30) + month + day
        if (month < 3) r += 2
        r -= if (year < 2000) 4 else 8
        r = (r % 30 + 30) % 30 

        return when {
            r < 2 -> "New Moon"
            r < 7 -> "Waxing Crescent"
            r < 10 -> "First Quarter"
            r < 15 -> "Waxing Gibbous"
            r < 18 -> "Full Moon"
            r < 22 -> "Waning Gibbous"
            r < 25 -> "Last Quarter"
            r < 29 -> "Waning Crescent"
            else -> "New Moon"
        }
    }

    private fun deriveAqi(humidity: Int, windSpeed: Double): Int {
        return (20 + (humidity / 5) - (windSpeed * 2)).toInt().coerceIn(10, 150)
    }

    private fun deriveUvi(isDay: Boolean, id: Int): Int {
        if (!isDay) return 0
        return when (id) {
            800 -> 8
            in 801..802 -> 5
            else -> 2
        }
    }

    fun getLabelsForLanguage(lang: String): Map<String, String> {
        return when (lang) {
            "Spanish" -> mapOf(
                "today" to "Hoy",
                "forecast" to "Pronóstico de 7 días",
                "astronomy" to "Astronomía",
                "running" to "Idoneidad para correr",
                "rain" to "Lluvia",
                "wind" to "Viento",
                "humidity" to "Humedad",
                "excellent" to "Excelente",
                "good" to "Bueno",
                "running_rec" to "¡Clima perfecto para correr!",
                "low_risk" to "Riesgo bajo",
                "moon_phase_mock" to "Gibosa creciente",
                "report" to "Reportar un problema",
                "updated" to "Última actualización: Hoy a las",
                "aqi" to "ICA",
                "uv" to "Índice UV",
                "pollen" to "Polen",
                "dew" to "Punto de rocío",
                "pressure" to "Presión",
                "visibility" to "Visibilidad",
                "stable" to "Estable",
                "clear" to "Despejado",
                "moderate" to "Moderado",
                "very_dry" to "Muy seco",
                "map" to "Mapa del tiempo",
                "trends" to "Tendencias"
            )
            "French" -> mapOf(
                "today" to "Aujourd'hui",
                "forecast" to "Prévisions sur 7 jours",
                "astronomy" to "Astronomie",
                "running" to "Aptitude à la course",
                "rain" to "Pluie",
                "wind" to "Vent",
                "humidity" to "Humidité",
                "excellent" to "Excellent",
                "good" to "Bon",
                "running_rec" to "Météo parfaite pour courir !",
                "low_risk" to "Risque faible",
                "moon_phase_mock" to "Gibbeuse croissante",
                "report" to "Signaler un problème",
                "updated" to "Dernière mise à jour : Aujourd'hui à",
                "aqi" to "IQA",
                "uv" to "Indice UV",
                "pollen" to "Pollen",
                "dew" to "Point de rosée",
                "pressure" to "Pression",
                "visibility" to "Visibilité",
                "stable" to "Stable",
                "clear" to "Clair",
                "moderate" to "Modéré",
                "very_dry" to "Très sec",
                "map" to "Carte météo",
                "trends" to "Tendances"
            )
            "German" -> mapOf(
                "today" to "Heute",
                "forecast" to "7-Tage-Vorhersage",
                "astronomy" to "Astronomie",
                "running" to "Laufeignung",
                "rain" to "Regen",
                "wind" to "Wind",
                "humidity" to "Feuchtigkeit",
                "excellent" to "Ausgezeichnet",
                "good" to "Gut",
                "running_rec" to "Perfektes Laufwetter!",
                "low_risk" to "Geringes Risiko",
                "moon_phase_mock" to "Zunehmender Dreiviertelmond",
                "report" to "Problem melden",
                "updated" to "Zuletzt aktualisiert: Heute um",
                "aqi" to "AQI",
                "uv" to "UV-Index",
                "pollen" to "Pollen",
                "dew" to "Taupunkt",
                "pressure" to "Luftdruck",
                "visibility" to "Sichtweite",
                "stable" to "Stabil",
                "clear" to "Klar",
                "moderate" to "Mäßig",
                "very_dry" to "Sehr trocken",
                "map" to "Wetterkarte",
                "trends" to "Trends"
            )
            "Italian" -> mapOf(
                "today" to "Oggi",
                "forecast" to "Previsioni 7 giorni",
                "astronomy" to "Astronomia",
                "running" to "Idoneità alla corsa",
                "rain" to "Pioggia",
                "wind" to "Vento",
                "humidity" to "Umidità",
                "excellent" to "Eccellente",
                "good" to "Buono",
                "running_rec" to "Meteo perfetto per correre!",
                "low_risk" to "Rischio basso",
                "moon_phase_mock" to "Gibbosa crescente",
                "report" to "Segnala un problema",
                "updated" to "Ultimo aggiornamento: Oggi alle",
                "aqi" to "IQA",
                "uv" to "Indice UV",
                "pollen" to "Polline",
                "dew" to "Punto di rugiada",
                "pressure" to "Pressione",
                "visibility" to "Visibilità",
                "stable" to "Stabile",
                "clear" to "Sereno",
                "moderate" to "Moderato",
                "very_dry" to "Molto secco",
                "map" to "Mappa Meteo",
                "trends" to "Tendenze"
            )
            "Portuguese" -> mapOf(
                "today" to "Hoje",
                "forecast" to "Previsão de 7 dias",
                "astronomy" to "Astronomia",
                "running" to "Adequação para corrida",
                "rain" to "Chuva",
                "wind" to "Vento",
                "humidity" to "Humidade",
                "excellent" to "Excelente",
                "good" to "Bom",
                "running_rec" to "Tempo perfeito para correr!",
                "low_risk" to "Risco baixo",
                "moon_phase_mock" to "Gibosa crescente",
                "report" to "Reportar um problema",
                "updated" to "Última atualização: Hoje às",
                "aqi" to "IQA",
                "uv" to "Índice UV",
                "pollen" to "Pólen",
                "dew" to "Ponto de orvalho",
                "pressure" to "Pressão",
                "visibility" to "Visibilidade",
                "stable" to "Estável",
                "clear" to "Limpo",
                "moderate" to "Moderado",
                "very_dry" to "Muito seco",
                "map" to "Mapa do Tempo",
                "trends" to "Tendências"
            )
            "Dutch" -> mapOf(
                "today" to "Vandaag",
                "forecast" to "7-daagse voorspelling",
                "astronomy" to "Astronomie",
                "running" to "Hardloopgeschiktheid",
                "rain" to "Regen",
                "wind" to "Wind",
                "humidity" to "Luchtvochtigheid",
                "excellent" to "Uitstekend",
                "good" to "Goed",
                "running_rec" to "Perfect weer voor een loopje!",
                "low_risk" to "Laag risico",
                "moon_phase_mock" to "Wassende maan",
                "report" to "Meld een probleem",
                "updated" to "Laatst bijgewerkt: Vandaag om",
                "aqi" to "LKI",
                "uv" to "UV-index",
                "pollen" to "Pollen",
                "dew" to "Dauwpunt",
                "pressure" to "Luchtdruk",
                "visibility" to "Zichtbaarheid",
                "stable" to "Stabiel",
                "clear" to "Helder",
                "moderate" to "Matig",
                "very_dry" to "Zeer droog",
                "map" to "Weerkaart",
                "trends" to "Trends"
            )
            "Russian" -> mapOf(
                "today" to "Сегодня",
                "forecast" to "Прогноз на 7 дней",
                "astronomy" to "Астрономия",
                "running" to "Пригодность для бега",
                "rain" to "Осадки",
                "wind" to "Ветер",
                "humidity" to "Влажность",
                "excellent" to "Отлично",
                "good" to "Хорошо",
                "running_rec" to "Идеальная погода для пробежки!",
                "low_risk" to "Низкий риск",
                "moon_phase_mock" to "Растущая Луна",
                "report" to "Сообщить о проблеме",
                "updated" to "Обновлено: сегодня в",
                "aqi" to "ИКА",
                "uv" to "УФ-индекс",
                "pollen" to "Пыльца",
                "dew" to "Точка росы",
                "pressure" to "Давление",
                "visibility" to "Видимость",
                "stable" to "Стабильно",
                "clear" to "Ясно",
                "moderate" to "Умеренно",
                "very_dry" to "Очень сухо",
                "map" to "Карта погоды",
                "trends" to "Тренды"
            )
            "Chinese" -> mapOf(
                "today" to "今天",
                "forecast" to "7天预测",
                "astronomy" to "天文",
                "running" to "跑步适宜度",
                "rain" to "降雨",
                "wind" to "风速",
                "humidity" to "湿度",
                "excellent" to "极好",
                "good" to "良好",
                "running_rec" to "非常适合户外跑步！",
                "low_risk" to "低风险",
                "moon_phase_mock" to "盈凸月",
                "report" to "报告问题",
                "updated" to "最后更新：今天",
                "aqi" to "空气质量",
                "uv" to "紫外线指数",
                "pollen" to "花粉",
                "dew" to "露点",
                "pressure" to "气压",
                "visibility" to "能见度",
                "stable" to "稳定",
                "clear" to "晴朗",
                "moderate" to "中等",
                "very_dry" to "非常干燥",
                "map" to "天气地图",
                "trends" to "趋势"
            )
            "Japanese" -> mapOf(
                "today" to "今日",
                "forecast" to "7日間予報",
                "astronomy" to "天文",
                "running" to "ランニング適性",
                "rain" to "雨",
                "wind" to "風速",
                "humidity" to "湿度",
                "excellent" to "最適",
                "good" to "良好",
                "running_rec" to "ランニングに最適な天気です！",
                "low_risk" to "低リスク",
                "moon_phase_mock" to "上弦の月",
                "report" to "問題を報告",
                "updated" to "最終更新：今日",
                "aqi" to "空気質",
                "uv" to "UV指数",
                "pollen" to "花粉",
                "dew" to "露点",
                "pressure" to "気圧",
                "visibility" to "視界",
                "stable" to "安定",
                "clear" to "快晴",
                "moderate" to "適度",
                "very_dry" to "非常に乾燥",
                "map" to "天気図",
                "trends" to "トレンド"
            )
            else -> mapOf(
                "today" to "Today",
                "forecast" to "7-Day Forecast",
                "astronomy" to "Astronomy",
                "running" to "Running Suitability",
                "rain" to "Rain",
                "wind" to "Wind Speed",
                "humidity" to "Humidity",
                "excellent" to "Excellent",
                "good" to "Good",
                "running_rec" to "Perfect weather for an outdoor run!",
                "low_risk" to "Low Risk",
                "moon_phase_mock" to "Waxing Gibbous",
                "report" to "Report an Issue",
                "updated" to "Last updated: Today at",
                "aqi" to "AQI",
                "uv" to "UV Index",
                "pollen" to "Pollen",
                "dew" to "Dew Point",
                "pressure" to "Pressure",
                "visibility" to "Visibility",
                "stable" to "Stable",
                "clear" to "Clear",
                "moderate" to "Moderate",
                "very_dry" to "Very Dry",
                "map" to "Weather Map",
                "trends" to "Weather Trends"
            )
        }
    }

    private fun mapConditionToPicPath(id: Int): String {
        return when (id) {
            in 200..232 -> "storm"
            in 300..531 -> "rainy"
            in 600..622 -> "windy"
            in 701..781 -> "windy"
            800 -> "sunny"
            801 -> "cloudy_sunny"
            in 802..804 -> "cloudy"
            else -> "sunny"
        }
    }

    private fun formatTime(dt: Long): String {
        val date = Date(dt * 1000)
        return SimpleDateFormat("h a", Locale.ENGLISH).format(date)
    }

    private fun formatTimeFull(dt: Long): String {
        val date = Date(dt * 1000)
        return SimpleDateFormat("hh:mm a", Locale.ENGLISH).format(date)
    }

    private fun formatFullDate(dt: Long): String {
        val date = Date(dt * 1000)
        return SimpleDateFormat("EEE MMMM dd | hh:mm a", Locale.ENGLISH).format(date)
    }

    private fun getDayName(dateStr: String): String {
        return try {
            val date = SimpleDateFormat("yyyy-MM-dd", Locale.ENGLISH).parse(dateStr)
            SimpleDateFormat("EEE", Locale.ENGLISH).format(date ?: Date())
        } catch (e: Exception) {
            dateStr
        }
    }
}

sealed class WeatherResult {
    data class Success(val data: WeatherData) : WeatherResult()
    data class Error(val message: String) : WeatherResult()
}

data class WeatherData(
    val cityName: String,
    val currentCondition: String,
    val currentTemp: Int,
    val highTemp: Int,
    val lowTemp: Int,
    val dateText: String,
    val hourlyList: List<HourlyModel>,
    val futureList: List<FutureModel>,
    val rain: String,
    val wind: String,
    val humidity: String,
    val aqi: Int,
    val pollen: String,
    val uvIndex: Int,
    val dewPoint: Int,
    val pressure: Int,
    val visibility: Int,
    val runningCondition: String,
    val runningRecommendation: String,
    val sunrise: String,
    val sunset: String,
    val moonrise: String,
    val moonset: String,
    val moonPhase: String,
    val lastUpdate: String,
    val weatherSource: String,
    val isDay: Boolean,
    val conditionCode: Int,
    val labels: Map<String, String>,
    val lat: Double,
    val lon: Double
)
