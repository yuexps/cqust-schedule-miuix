import SwiftUI
import WidgetKit

private let appGroupId = "group.top.msfxp.schedule.ios"
private let snapshotFileName = "widget-snapshot.json"

// 从包内 embedded.mobileprovision 提取当前实际生效的 App Group 列表
private func readProvisionedAppGroups() -> [String] {
    guard let url = Bundle.main.url(forResource: "embedded", withExtension: "mobileprovision"),
          let data = try? Data(contentsOf: url),
          let start = data.range(of: Data("<?xml".utf8)),
          let end = data.range(of: Data("</plist>".utf8), in: start.lowerBound..<data.endIndex) else {
        return []
    }
    let plistData = data[start.lowerBound..<end.upperBound]
    guard let plist = try? PropertyListSerialization.propertyList(from: plistData, format: nil) as? [String: Any],
          let entitlements = plist["Entitlements"] as? [String: Any],
          let groups = entitlements["com.apple.security.application-groups"] as? [String] else {
        return []
    }
    return groups.filter { !$0.isEmpty && !$0.contains("*") }
}

private func resolveAppGroupContainerURL() -> URL? {
    let manager = FileManager.default
    for groupId in readProvisionedAppGroups() {
        if let url = manager.containerURL(forSecurityApplicationGroupIdentifier: groupId) {
            return url
        }
    }
    if let url = manager.containerURL(forSecurityApplicationGroupIdentifier: appGroupId) {
        return url
    }
    guard let bundleId = Bundle.main.bundleIdentifier,
          let lastDot = bundleId.lastIndex(of: ".") else {
        return nil
    }
    let mainBundleId = String(bundleId[..<lastDot])
    return manager.containerURL(forSecurityApplicationGroupIdentifier: "group.\(mainBundleId)")
}

// MARK: - Snapshot Contract (matches Kotlin IosWidgetSnapshot)

struct WidgetSnapshotItem: Codable, Hashable {
    let title: String
    let subtitle: String
    let startTime: String
    let endTime: String
    let colorHex: String
    let isExam: Bool
}

struct WidgetSnapshotDay: Codable, Hashable {
    let date: String
    let weekday: Int
    let weekNumber: Int?
    let isVacation: Bool
    let items: [WidgetSnapshotItem]
}

struct WidgetSnapshotPayload: Codable {
    let version: Int
    let generatedDate: String
    let expiresDate: String
    let days: [WidgetSnapshotDay]
}

// MARK: - Timeline Entry & Provider

struct CourseWidgetEntry: TimelineEntry {
    let date: Date
    let weekdayText: String
    let weekLabel: String
    let items: [WidgetSnapshotItem]
    let isEmpty: Bool
}

struct CourseWidgetProvider: TimelineProvider {
    func placeholder(in context: Context) -> CourseWidgetEntry {
        CourseWidgetEntry(
            date: Date(),
            weekdayText: "周四",
            weekLabel: "第16周",
            items: [
                WidgetSnapshotItem(title: "高等数学", subtitle: "笃行楼 201 张老师", startTime: "08:30", endTime: "10:10", colorHex: "#2563eb", isExam: false),
                WidgetSnapshotItem(title: "大学物理", subtitle: "慎思楼 305 李老师", startTime: "10:30", endTime: "12:10", colorHex: "#10b981", isExam: false)
            ],
            isEmpty: false
        )
    }

    func getSnapshot(in context: Context, completion: @escaping (CourseWidgetEntry) -> Void) {
        completion(loadEntry(for: Date()) ?? placeholder(in: context))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<CourseWidgetEntry>) -> Void) {
        let now = Date()
        let entry = loadEntry(for: now) ?? CourseWidgetEntry(
            date: now,
            weekdayText: weekdayName(for: now),
            weekLabel: "未同步",
            items: [],
            isEmpty: true
        )
        let nextRefresh = nextBoundaryDate(after: now, items: entry.items)
        completion(Timeline(entries: [entry], policy: .after(nextRefresh)))
    }

    private func loadEntry(for date: Date) -> CourseWidgetEntry? {
        guard let url = resolveAppGroupContainerURL()?
            .appendingPathComponent(snapshotFileName),
              let data = try? Data(contentsOf: url),
              let payload = try? JSONDecoder().decode(WidgetSnapshotPayload.self, from: data) else {
            return nil
        }

        let dateKey = formatDateKey(date)
        guard let day = payload.days.first(where: { $0.date == dateKey }) else {
            return nil
        }
        let nowMinutes = minutesOfDay(date)
        let upcoming = day.isVacation ? [] : day.items.filter {
            let end = parseMinutes($0.endTime)
            return end == Int.max || end > nowMinutes
        }
        let weekLabel: String
        if day.isVacation || day.weekNumber == nil {
            weekLabel = "假期中"
        } else {
            weekLabel = "第\(day.weekNumber!)周"
        }
        return CourseWidgetEntry(
            date: date,
            weekdayText: weekdayName(for: date),
            weekLabel: weekLabel,
            items: upcoming,
            isEmpty: upcoming.isEmpty
        )
    }

    private func nextBoundaryDate(after date: Date, items: [WidgetSnapshotItem]) -> Date {
        let calendar = Calendar.current
        let midnight = calendar.startOfDay(for: calendar.date(byAdding: .day, value: 1, to: date) ?? date.addingTimeInterval(3600))
        let nowMinutes = minutesOfDay(date)

        var candidateMinutes: [Int] = []
        for item in items {
            let s = parseMinutes(item.startTime)
            let e = parseMinutes(item.endTime)
            if s != Int.max && s > nowMinutes { candidateMinutes.append(s) }
            if e != Int.max && e > nowMinutes { candidateMinutes.append(e) }
        }
        guard let nextMin = candidateMinutes.min(),
              let boundary = calendar.date(bySettingHour: nextMin / 60, minute: nextMin % 60, second: 0, of: date),
              boundary < midnight else {
            return midnight
        }
        return boundary
    }
}

// MARK: - Widget Bundle & Entry View

@main
struct CqustCourseWidgetBundle: WidgetBundle {
    var body: some Widget {
        CqustCourseWidget()
    }
}

struct CqustCourseWidget: Widget {
    let kind: String = "CqustCourseWidget"

    var body: some WidgetConfiguration {
        StaticConfiguration(kind: kind, provider: CourseWidgetProvider()) { entry in
            CourseWidgetRootView(entry: entry)
        }
        .configurationDisplayName("重科课表")
        .description("查看今日待上课程与时间教室")
        .supportedFamilies([.systemSmall, .systemMedium, .systemLarge])
    }
}

private struct CourseWidgetRootView: View {
    @Environment(\.widgetFamily) private var family
    @Environment(\.colorScheme) private var colorScheme
    let entry: CourseWidgetEntry

    private var bgColor: Color {
        colorScheme == .dark ? Color(hex: "#1C1C1E") : Color(hex: "#F7F7F7")
    }

    var body: some View {
        let content = Group {
            switch family {
            case .systemSmall:
                CompactWidgetView(entry: entry)
            case .systemLarge:
                LargeWidgetView(entry: entry)
            default:
                MediumWidgetView(entry: entry)
            }
        }
        .padding(family == .systemSmall ? 12 : 14)

        if #available(iOS 17.0, *) {
            content.containerBackground(bgColor, for: .widget)
        } else {
            content
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(bgColor)
        }
    }
}

// MARK: - Small / Medium / Large Views

private struct CompactWidgetView: View {
    let entry: CourseWidgetEntry

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HeaderRow(left: entry.weekdayText, right: entry.weekLabel)
            if entry.isEmpty {
                Spacer()
                Text("今天没有课啦")
                    .font(.system(size: 13, weight: .medium))
                    .foregroundColor(.secondary)
                    .frame(maxWidth: .infinity, alignment: .center)
                Spacer()
            } else {
                ForEach(Array(entry.items.prefix(2).enumerated()), id: \.offset) { idx, item in
                    WidgetCourseRow(item: item, isActive: idx == 0, showTimeInline: true, statusText: nil)
                }
                Spacer(minLength: 0)
            }
        }
    }
}

private struct MediumWidgetView: View {
    let entry: CourseWidgetEntry

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HeaderRow(left: "今天 / \(entry.weekdayText)", right: entry.weekLabel)
            if entry.isEmpty {
                Spacer()
                Text("今天没有课啦")
                    .font(.system(size: 14, weight: .medium))
                    .foregroundColor(.secondary)
                    .frame(maxWidth: .infinity, alignment: .center)
                Spacer()
            } else {
                ForEach(Array(entry.items.prefix(2).enumerated()), id: \.offset) { idx, item in
                    HStack(alignment: .center, spacing: 8) {
                        VStack(alignment: .trailing, spacing: 2) {
                            Text(item.startTime)
                                .font(.system(size: 11, weight: .bold))
                                .foregroundColor(.primary)
                            Text(item.endTime)
                                .font(.system(size: 10))
                                .foregroundColor(.secondary.opacity(0.75))
                        }
                        .frame(width: 38, alignment: .trailing)

                        WidgetCourseRow(
                            item: item,
                            isActive: idx == 0,
                            showTimeInline: false,
                            statusText: idx == 0 ? statusLabel(for: item, now: entry.date) : nil
                        )
                    }
                }
                Spacer(minLength: 0)
            }
        }
    }
}

private struct LargeWidgetView: View {
    let entry: CourseWidgetEntry

    var body: some View {
        VStack(alignment: .leading, spacing: 10) {
            HeaderRow(left: "今天 / \(entry.weekdayText)", right: entry.weekLabel)
            if entry.isEmpty {
                Spacer()
                Text("今天没有课啦")
                    .font(.system(size: 15, weight: .medium))
                    .foregroundColor(.secondary)
                    .frame(maxWidth: .infinity, alignment: .center)
                Spacer()
            } else {
                ForEach(Array(entry.items.prefix(5).enumerated()), id: \.offset) { idx, item in
                    WidgetCourseRow(
                        item: item,
                        isActive: idx == 0,
                        showTimeInline: true,
                        statusText: idx == 0 ? statusLabel(for: item, now: entry.date) : nil
                    )
                }
                Spacer(minLength: 0)
            }
        }
    }
}

private struct HeaderRow: View {
    let left: String
    let right: String

    var body: some View {
        HStack {
            Text(left)
                .font(.system(size: 12))
                .foregroundColor(.secondary)
            Spacer()
            Text(right)
                .font(.system(size: 11))
                .foregroundColor(.secondary.opacity(0.75))
        }
    }
}

private struct WidgetCourseRow: View {
    let item: WidgetSnapshotItem
    let isActive: Bool
    let showTimeInline: Bool
    let statusText: String?

    var body: some View {
        HStack(spacing: 8) {
            RoundedRectangle(cornerRadius: 2, style: .continuous)
                .fill(Color(hex: item.colorHex))
                .frame(width: 3, height: showTimeInline ? 36 : 28)

            VStack(alignment: .leading, spacing: 2) {
                Text(item.title)
                    .font(.system(size: 13, weight: .bold))
                    .foregroundColor(.primary)
                    .lineLimit(1)
                if showTimeInline {
                    Text("\(item.startTime)-\(item.endTime)")
                        .font(.system(size: 10))
                        .foregroundColor(.secondary)
                        .lineLimit(1)
                }
                if !item.subtitle.isEmpty {
                    Text(item.subtitle)
                        .font(.system(size: 10))
                        .foregroundColor(.secondary.opacity(0.8))
                        .lineLimit(1)
                }
            }
            Spacer(minLength: 0)
            if let statusText = statusText {
                Text(statusText)
                    .font(.system(size: 11, weight: .bold))
                    .foregroundColor(Color(hex: "#2196F3"))
            }
        }
        .padding(.horizontal, 8)
        .padding(.vertical, 6)
        .background(
            RoundedRectangle(cornerRadius: 12, style: .continuous)
                .fill(isActive ? Color(hex: "#2196F3").opacity(0.10) : Color.clear)
        )
    }
}

// MARK: - Helpers

private func formatDateKey(_ date: Date) -> String {
    let formatter = DateFormatter()
    formatter.calendar = Calendar(identifier: .gregorian)
    formatter.dateFormat = "yyyy-MM-dd"
    return formatter.string(from: date)
}

private func weekdayName(for date: Date) -> String {
    let idx = Calendar.current.component(.weekday, from: date)
    let names = ["周日", "周一", "周二", "周三", "周四", "周五", "周六"]
    return names.indices.contains(idx - 1) ? names[idx - 1] : ""
}

private func minutesOfDay(_ date: Date) -> Int {
    let comps = Calendar.current.dateComponents([.hour, .minute], from: date)
    return (comps.hour ?? 0) * 60 + (comps.minute ?? 0)
}

private func parseMinutes(_ text: String) -> Int {
    let parts = text.split(separator: ":")
    guard parts.count == 2, let h = Int(parts[0]), let m = Int(parts[1]) else {
        return Int.max
    }
    return h * 60 + m
}

private func statusLabel(for item: WidgetSnapshotItem, now: Date) -> String? {
    let nowMin = minutesOfDay(now)
    let start = parseMinutes(item.startTime)
    let end = parseMinutes(item.endTime)
    guard start != Int.max, end != Int.max else { return nil }
    if nowMin >= start && nowMin < end {
        return "\(max(1, end - nowMin))分钟结束"
    } else if nowMin < start {
        let diff = start - nowMin
        return diff < 60 ? "\(max(1, diff))分钟后" : "\(diff / 60)小时后"
    }
    return nil
}

private extension Color {
    init(hex: String) {
        let cleaned = hex.trimmingCharacters(in: CharacterSet.alphanumerics.inverted)
        var int: UInt64 = 0
        Scanner(string: cleaned).scanHexInt64(&int)
        let r = Double((int >> 16) & 0xFF) / 255.0
        let g = Double((int >> 8) & 0xFF) / 255.0
        let b = Double(int & 0xFF) / 255.0
        self.init(red: r, green: g, blue: b)
    }
}
