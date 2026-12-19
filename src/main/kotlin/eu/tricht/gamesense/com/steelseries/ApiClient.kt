package eu.tricht.gamesense.com.steelseries

import eu.tricht.gamesense.com.steelseries.model.Event
import eu.tricht.gamesense.com.steelseries.model.EventRegistration
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST

interface ApiClient {
    @POST("/bind_game_event")
    fun addEvent(@Body body: EventRegistration): Call<Any>
    @POST("/bind_game_event")
    fun bindLighting(@Body body: Map<String, @JvmSuppressWildcards Any>): Call<Any>
    @POST("/game_metadata")
    fun metadata(@Body body: Map<String, @JvmSuppressWildcards Any>): Call<Any>
    @POST("/stop_game")
    fun stop(@Body body: Map<String, String>): Call<Any>
    @POST("/game_event")
    fun sendEvent(@Body body: Event): Call<Any>
    @GET("/")
    fun ping(): Call<Any>
}
