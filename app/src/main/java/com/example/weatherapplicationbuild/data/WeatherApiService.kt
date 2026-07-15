package com.example.weatherapplicationbuild.data

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Query

interface WeatherApiService {
    /**
     * Using OpenWeatherMap 2.5 Forecast API.
     * The 32-character hex key is standard for OpenWeatherMap.
     */
    @GET("data/2.5/forecast")
    suspend fun getForecast(
        @Query("appid") apiKey: String,
        @Query("q") location: String,
        @Query("units") units: String = "metric"
    ): OpenWeatherResponse

    @GET("geo/1.0/direct")
    suspend fun searchLocations(
        @Query("appid") apiKey: String,
        @Query("q") query: String,
        @Query("limit") limit: Int = 5
    ): List<GeocodingResponse>

    companion object {
        private const val BASE_URL = "https://api.openweathermap.org/"

        fun create(): WeatherApiService {
            return Retrofit.Builder()
                .baseUrl(BASE_URL)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(WeatherApiService::class.java)
        }
    }
}
