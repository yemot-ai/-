package com.yemotai.rhythm
data class LyricLine(val timeMs: Long, val text: String)
object LrcParser {
 private val stamp = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?]""")
 fun parse(input: String): List<LyricLine> = input.lineSequence().flatMap { line ->
  val matches = stamp.findAll(line).toList()
  val lyric = stamp.replace(line, "").trim()
  matches.map { m ->
   val min=m.groupValues[1].toLong(); val sec=m.groupValues[2].toLong()
   val fraction=m.groupValues[3].padEnd(3,'0').ifEmpty { "000" }.toLong()
   LyricLine((min*60+sec)*1000+fraction,lyric)
  }
 }.sortedBy { it.timeMs }
}
