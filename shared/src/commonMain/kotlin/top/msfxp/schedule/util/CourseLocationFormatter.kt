package top.msfxp.schedule.util

import kotlin.concurrent.Volatile

// 课程地点解析与规范化工具
object CourseLocationFormatter {

    const val CAMPUS_HUXI = "虎溪校区"
    const val CAMPUS_JINFENG = "金凤校区"
    private const val MAX_DISPLAY_CACHE_SIZE = 256

    @Volatile
    private var displayCache: Map<String, String> = emptyMap()

    // 虎溪校区字母楼栋与标准楼名映射
    private val HUXI_BUILDING_NAME_BY_LETTER = mapOf(
        'A' to "教学主楼",
        'B' to "教学主楼",
        'C' to "教学主楼",
        'D' to "教学主楼",
        'K' to "笃行楼",
        'L' to "砺志楼",
        'M' to "知行楼",
        'E' to "博学楼",
        'F' to "博学楼",
        'G' to "厚德楼",
        'H' to "厚德楼",
        'I' to "逸夫楼"
    )

    // 金凤校区北区字母楼栋与标准楼名映射
    private val JINFENG_BUILDING_NAME_BY_LETTER = mapOf(
        'A' to "实验楼",
        'B' to "第一教学楼",
        'C' to "第二教学楼",
        'D' to "综合楼",
        'E' to "立行体育馆"
    )

    // 按校区归类的已知规范楼栋名
    private val KNOWN_BUILDING_NAMES_BY_CAMPUS = mapOf(
        CAMPUS_HUXI to HUXI_BUILDING_NAME_BY_LETTER.values.distinct().sortedByDescending { it.length },
        CAMPUS_JINFENG to JINFENG_BUILDING_NAME_BY_LETTER.values.distinct().sortedByDescending { it.length }
    )

    private val LETTER_ROOM_REGEX = Regex("""^([A-Za-z])(?:栋)?([A-Za-z]?\d+.*)$""")

    // 仅匹配开头的校区前缀，避免地点文本中其他“校区”字样造成误判
    private val CAMPUS_PREFIX_REGEX = Regex("""^(虎溪|金凤)\s*(?:校区)?""")

    // 解析后的地点结构
    data class ParsedLocation(
        val campus: String = "",
        val building: String = "",
        val room: String = "",
        val detail: String = ""
    ) {
        // 完整展示文本
        val displayText: String
            get() = if (building.isNotBlank() || room.isNotBlank()) {
                listOf(campus, building, room).filter { it.isNotBlank() }.joinToString(" ")
            } else {
                listOf(campus, detail).filter { it.isNotBlank() }.joinToString(" ")
            }
    }

    // 解析虎溪与金凤校区原始地点文本
    fun parse(raw: String): ParsedLocation {
        val trimmed = raw.trim()
        if (trimmed.isBlank() || trimmed == "待定" || trimmed.contains("未安排")) {
            return ParsedLocation(detail = trimmed)
        }

        val campusMatch = CAMPUS_PREFIX_REGEX.find(trimmed)
            ?: return ParsedLocation(detail = trimmed)
        val campus = when (campusMatch.groupValues[1]) {
            "虎溪" -> CAMPUS_HUXI
            "金凤" -> CAMPUS_JINFENG
            else -> return ParsedLocation(detail = trimmed)
        }
        val buildingMap = when (campus) {
            CAMPUS_HUXI -> HUXI_BUILDING_NAME_BY_LETTER
            CAMPUS_JINFENG -> JINFENG_BUILDING_NAME_BY_LETTER
            else -> return ParsedLocation(detail = trimmed)
        }

        val remainder = trimmed.substring(campusMatch.range.last + 1).trim()
        if (remainder.isBlank()) return ParsedLocation(campus = campus)

        // 优先匹配已经规范化的楼栋名称
        val knownBuilding = KNOWN_BUILDING_NAMES_BY_CAMPUS[campus]
            .orEmpty()
            .firstOrNull { remainder.startsWith(it) }
        if (knownBuilding != null) {
            return ParsedLocation(
                campus = campus,
                building = knownBuilding,
                room = remainder.removePrefix(knownBuilding).trim()
            )
        }

        // 匹配字母楼栋编号，例如 A101、B栋201
        val match = LETTER_ROOM_REGEX.find(remainder)
        if (match != null) {
            val letter = match.groupValues[1].uppercase().first()
            val room = letter + match.groupValues[2]
                .removePrefix(letter.toString())
                .removePrefix(letter.toString().lowercase())
            return ParsedLocation(
                campus = campus,
                building = buildingMap[letter].orEmpty(),
                room = room
            )
        }

        return ParsedLocation(campus = campus, detail = remainder)
    }

    // 规范化为“校区 楼栋 教室”文本，未识别时保留原文
    fun format(raw: String): String {
        val trimmed = raw.trim()
        val parsed = parse(trimmed)
        if (parsed.campus.isBlank()) return trimmed
        return parsed.displayText
    }

    // 获取常规展示地点文本，虎溪与金凤省略校区前缀并走有界缓存
    fun formatDisplay(raw: String): String {
        displayCache[raw]?.let { return it }
        val formatted = format(raw)
        val result = when {
            formatted.startsWith("$CAMPUS_HUXI ") -> formatted.removePrefix("$CAMPUS_HUXI ").trim()
            formatted.startsWith("$CAMPUS_JINFENG ") -> formatted.removePrefix("$CAMPUS_JINFENG ").trim()
            else -> formatted
        }
        val current = displayCache
        val next = if (current.size >= MAX_DISPLAY_CACHE_SIZE) {
            mapOf(raw to result)
        } else {
            current + (raw to result)
        }
        displayCache = next
        return result
    }
}
