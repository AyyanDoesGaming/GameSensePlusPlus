package eu.tricht.gamesense.thchyoutube

import com.fasterxml.jackson.module.kotlin.jacksonObjectMapper
import retrofit2.Retrofit
import retrofit2.converter.jackson.JacksonConverterFactory

class ApiClientFactory {
    companion object {
        private val mapper by lazy { jacksonObjectMapper() }
        private val local by lazy { buildClient() }
        fun createApiClient(): ApiClient? {
            try {
                val client = local
                client.ping().execute()
                return client
            } catch (e: Exception) {
                println("Couldn't connect to th-ch's youtube music api")
                return null
            }
        }

        private fun buildClient(): ApiClient {
            val retrofit = Retrofit.Builder()
                .baseUrl("http://localhost:26538")
                .addConverterFactory(JacksonConverterFactory.create(mapper))
                .build()
            return retrofit.create(ApiClient::class.java)
        }
    }
}
