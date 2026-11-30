package top.msfxp.schedule.util

// 课程地点解析与规范化工具
object CourseLocationFormatter {

    const val CAMPUS_HUXI = "虎溪校区"
    const val CAMPUS_JINFENG = "金凤校区"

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

    // 已知楼栋名称
    private val KNOWN_BUILDING_NAMES_BY_CAMPUS = mapOf(
        CAMPUS_HUXI to HUXI_BUILDING_NAME_BY_LETTER.values.distinct()
            .sortedByDescending { it.length },
        CAMPUS_JINFENG to JINFENG_BUILDING_NAME_BY_LETTER.values.distinct()
            .sortedByDescending { it.length }
    )

    // 字母楼栋及教室编号解析
    private val LETTER_ROOM_REGEX =
        Regex("""^([A-Za-z])(?:栋)?([A-Za-z]?\d+.*)$""")

    // 仅匹配开头的校区前缀
    private val CAMPUS_PREFIX_REGEX =
        Regex("""^(虎溪|金凤)\s*(?:校区)?""")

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
                listOf(campus, building, room)
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
            } else {
                listOf(campus, detail)
                    .filter { it.isNotBlank() }
                    .joinToString(" ")
            }
    }

    // 解析原始地点文本
    fun parse(raw: String): ParsedLocation {
        val trimmed = raw.trim()

        if (trimmed.isBlank() ||
            trimmed == "待定" ||
            trimmed.contains("未安排")
        ) {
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

        val knownBuildingNames =
            KNOWN_BUILDING_NAMES_BY_CAMPUS[campus].orEmpty()

        val remainder = trimmed
            .substring(campusMatch.range.last + 1)
            .trim()

        if (remainder.isBlank()) {
            return ParsedLocation(campus = campus)
        }

        // 优先匹配已经规范化的楼栋名称
        val knownBuilding = knownBuildingNames.firstOrNull {
            remainder.startsWith(it)
        }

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

        return ParsedLocation(
            campus = campus,
            detail = remainder
        )
    }

    // 规范化为“校区 楼栋 教室”文本
    fun format(raw: String): String {
        val trimmed = raw.trim()
        val parsed = parse(trimmed)

        // 未识别校区时保留原始文本
        if (parsed.campus.isBlank()) return trimmed

        return parsed.displayText
    }

    // 常规展示文本：保留原有虎溪校区省略前缀的行为
    // 金凤校区也省略前缀
    fun formatDisplay(raw: String): String {
        val formatted = format(raw)

        return when {
            formatted.startsWith("$CAMPUS_HUXI ") ->
                formatted.removePrefix("$CAMPUS_HUXI ").trim()

            formatted.startsWith("$CAMPUS_JINFENG ") ->
                formatted.removePrefix("$CAMPUS_JINFENG ").trim()

            else -> formatted
        }
    }
}
