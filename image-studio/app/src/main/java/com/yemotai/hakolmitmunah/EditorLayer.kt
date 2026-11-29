package com.yemotai.hakolmitmunah

import android.graphics.Bitmap

sealed interface EditorLayer {
    val id: String
    val visible: Boolean
}

data class PhotoLayer(
    override val id: String,
    val bitmap: Bitmap,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val scale: Float = 0.42f,
    val rotation: Float = 0f,
    val isBase: Boolean = false,
    override val visible: Boolean = true
) : EditorLayer

data class TextLayer(
    override val id: String,
    val text: String,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val size: Float = 0.065f,
    val color: Int = android.graphics.Color.WHITE,
    val bold: Boolean = true,
    val rotation: Float = 0f,
    val outline: Boolean = true,
    override val visible: Boolean = true
) : EditorLayer

data class BrushPoint(val x: Float, val y: Float)

data class BrushLayer(
    override val id: String,
    val points: List<BrushPoint>,
    val color: Int,
    val width: Float,
    override val visible: Boolean = true
) : EditorLayer

enum class StudioTool { SELECT, DRAW }
