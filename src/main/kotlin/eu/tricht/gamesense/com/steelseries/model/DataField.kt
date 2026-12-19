package eu.tricht.gamesense.com.steelseries.model

import com.fasterxml.jackson.annotation.JsonProperty

data class DataField(
    @get:JsonProperty("context-frame-key")
    val contextFrameKey: String,
    val label: String
)
