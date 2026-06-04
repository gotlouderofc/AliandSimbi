package com.example.data

import androidx.room.TypeConverter
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory

class Converters {
    private val moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()
    
    private val paragraphListType = Types.newParameterizedType(List::class.java, ScriptParagraph::class.java)
    private val adapter = moshi.adapter<List<ScriptParagraph>>(paragraphListType)

    @TypeConverter
    fun fromParagraphList(paragraphs: List<ScriptParagraph>?): String {
        return adapter.toJson(paragraphs ?: emptyList())
    }

    @TypeConverter
    fun toParagraphList(value: String?): List<ScriptParagraph> {
        if (value.isNullOrEmpty()) return emptyList()
        return adapter.fromJson(value) ?: emptyList()
    }
}
