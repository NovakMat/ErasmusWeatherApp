package com.example.weatherapplicationbuild.data

import com.google.gson.annotations.SerializedName

data class OpenWeatherResponse(
    @SerializedName("city") val city: City,
    @SerializedName("list") val list: List<ForecastItem>
)

data class City(
    @SerializedName("name") val name: String,
    @SerializedName("sunrise") val sunrise: Long,
    @SerializedName("sunset") val sunset: Long,
    @SerializedName("coord") val coord: Coord
)

data class Coord(
    @SerializedName("lat") val lat: Double,
    @SerializedName("lon") val lon: Double
)

data class ForecastItem(
    @SerializedName("dt") val dt: Long,
    @SerializedName("main") val main: MainData,
    @SerializedName("weather") val weather: List<WeatherDescription>,
    @SerializedName("wind") val wind: WindData,
    @SerializedName("visibility") val visibility: Int,
    @SerializedName("dt_txt") val dtTxt: String,
    @SerializedName("pop") val pop: Double = 0.0
)

data class MainData(
    @SerializedName("temp") val temp: Double,
    @SerializedName("temp_max") val tempMax: Double,
    @SerializedName("temp_min") val tempMin: Double,
    @SerializedName("pressure") val pressure: Int,
    @SerializedName("humidity") val humidity: Int
)

data class WeatherDescription(
    @SerializedName("main") val main: String,
    @SerializedName("description") val description: String,
    @SerializedName("id") val id: Int
)

data class WindData(
    @SerializedName("speed") val speed: Double
)

data class GeocodingResponse(
    @SerializedName("name") val name: String,
    @SerializedName("lat") val lat: Double,
    @SerializedName("lon") val lon: Double,
    @SerializedName("country") val country: String,
    @SerializedName("state") val state: String? = null
)
