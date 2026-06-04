package com.example.data

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class ScriptParagraph(
    val id: String,
    val type: ParagraphType,
    val text: String
)
