package top.msfxp.schedule.data.db

import androidx.room.ConstructedBy
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import androidx.room.RoomDatabaseConstructor
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import kotlinx.coroutines.flow.Flow
import top.msfxp.schedule.data.model.Course
import top.msfxp.schedule.data.model.CourseAdjustment
import top.msfxp.schedule.data.model.CourseAdjustmentWithMeta
import top.msfxp.schedule.data.model.CourseEvent
import top.msfxp.schedule.data.model.CourseEventWithMeta
import top.msfxp.schedule.data.model.CourseGradeRecord
import top.msfxp.schedule.data.model.CourseTable
import top.msfxp.schedule.data.model.CourseWithEvents
import top.msfxp.schedule.data.model.ExamRecord
import top.msfxp.schedule.data.model.Semester

// 课表颜色投影，同步入库前保留自定义配色
data class CourseColorEntry(
    val id: String,
    val colorIndex: Int
)

// 课表数据库数据访问接口
@Dao
interface ScheduleDao {

    // 课表元数据操作
    @Query("SELECT * FROM course_tables LIMIT 1")
    fun getDefaultCourseTable(): Flow<CourseTable?>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCourseTable(table: CourseTable)

    // 提取指定学期全部已排教学事件
    @Transaction
    @Query("""
        SELECT 
            e.id, e.courseId, e.tableId, e.week, e.day, e.startSection, e.endSection,
            e.location, e.teacher, e.projectName, e.studentCount,
            c.name as courseName, c.courseCode as courseCode, c.credit as credit,
            c.category as category, e.eventType as courseType, c.colorIndex as colorIndex
        FROM course_events e
        INNER JOIN courses c ON e.courseId = c.id
        WHERE e.tableId = :tableId AND e.semesterId = :semesterId
          AND e.day > 0 AND e.startSection != 0
        ORDER BY e.week ASC, e.day ASC, e.startSection ASC
    """)
    suspend fun getAllEventsForSemester(tableId: String, semesterId: String): List<CourseEventWithMeta>

    // 按学期隔离的课程聚合查询
    @Transaction
    @Query("SELECT * FROM courses WHERE tableId = :tableId AND semesterId = :semesterId ORDER BY name ASC")
    fun getAllCoursesWithEvents(tableId: String, semesterId: String): Flow<List<CourseWithEvents>>

    @Transaction
    @Query("SELECT * FROM courses WHERE tableId = :tableId AND semesterId = :semesterId ORDER BY name ASC")
    suspend fun getAllCoursesWithEventsOnce(tableId: String, semesterId: String): List<CourseWithEvents>

    @Query("SELECT COUNT(*) FROM courses WHERE tableId = :tableId AND semesterId = :semesterId")
    suspend fun countCoursesForSemester(tableId: String, semesterId: String): Int

    @Query("SELECT COUNT(*) FROM courses WHERE tableId = :tableId AND semesterId = :semesterId")
    fun observeCourseCountForSemester(tableId: String, semesterId: String): Flow<Int>

    @Query("SELECT id, colorIndex FROM courses WHERE tableId = :tableId AND semesterId = :semesterId")
    suspend fun getCourseColorsForSemester(tableId: String, semesterId: String): List<CourseColorEntry>

    @Query("UPDATE courses SET colorIndex = :colorIndex WHERE tableId = :tableId AND id = :courseId")
    suspend fun updateCourseColor(tableId: String, courseId: String, colorIndex: Int)

    // 原子操作：插入与清理
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCourses(courses: List<Course>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEvents(events: List<CourseEvent>)

    @Query("DELETE FROM courses WHERE tableId = :tableId AND semesterId = :semesterId")
    suspend fun deleteCoursesBySemester(tableId: String, semesterId: String)

    @Query("DELETE FROM course_events WHERE tableId = :tableId AND semesterId = :semesterId")
    suspend fun deleteEventsBySemester(tableId: String, semesterId: String)

    @Query("DELETE FROM courses WHERE tableId = :tableId")
    suspend fun deleteAllCoursesByTableId(tableId: String)

    @Query("DELETE FROM course_events WHERE tableId = :tableId")
    suspend fun deleteAllEventsByTableId(tableId: String)

    @Query("DELETE FROM exam_records WHERE tableId = :tableId")
    suspend fun deleteAllExamsByTableId(tableId: String)

    @Query("DELETE FROM course_grades WHERE tableId = :tableId")
    suspend fun deleteAllGradesByTableId(tableId: String)

    @Transaction
    suspend fun clearAllCoursesForTable(tableId: String) {
        deleteAllEventsByTableId(tableId)
        deleteAllCoursesByTableId(tableId)
        clearAllAdjustments(tableId)
        deleteAllExamsByTableId(tableId)
        deleteAllGradesByTableId(tableId)
    }

    @Transaction
    suspend fun replaceSemesterCoursesAndEvents(
        tableId: String,
        semesterId: String,
        courses: List<Course>,
        events: List<CourseEvent>
    ) {
        deleteEventsBySemester(tableId, semesterId)
        deleteCoursesBySemester(tableId, semesterId)
        insertCourses(courses)
        insertEvents(events)
    }

    // 学期数据操作
    @Query("SELECT * FROM semesters ORDER BY schoolYear DESC, CAST(name AS INTEGER) DESC, CAST(id AS INTEGER) DESC")
    fun getAllSemesters(): Flow<List<Semester>>

    @Query("SELECT * FROM semesters WHERE isCurrent = 1 LIMIT 1")
    fun getCurrentSemester(): Flow<Semester?>

    @Query("SELECT * FROM semesters WHERE isCurrent = 1 LIMIT 1")
    suspend fun getCurrentSemesterOnce(): Semester?

    @Query("SELECT * FROM semesters WHERE id = :semesterId LIMIT 1")
    suspend fun getSemesterById(semesterId: String): Semester?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSemesters(semesters: List<Semester>)

    @Query("UPDATE semesters SET isCurrent = CASE WHEN id = :activeSemesterId THEN 1 ELSE 0 END")
    suspend fun setActiveSemester(activeSemesterId: String)

    @Query("UPDATE semesters SET startDate = :startDate WHERE id = :semesterId")
    suspend fun updateSemesterStartDate(semesterId: String, startDate: String)

    @Query("UPDATE semesters SET totalWeeks = :totalWeeks WHERE id = :semesterId")
    suspend fun updateSemesterTotalWeeks(semesterId: String, totalWeeks: Int)

    @Query("DELETE FROM semesters")
    suspend fun clearSemesters()

    @Transaction
    suspend fun replaceSemesters(semesters: List<Semester>, activeSemesterId: String) {
        clearSemesters()
        insertSemesters(semesters)
        setActiveSemester(activeSemesterId)
    }

    // 调课规则操作
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAdjustment(adjustment: CourseAdjustment)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAdjustments(adjustments: List<CourseAdjustment>)

    @Transaction
    @Query("""
        SELECT a.id, a.tableId, a.semesterId, a.courseId, a.eventType,
               a.originalWeek, a.originalDay, a.originalStartSection, a.originalEndSection, a.originalLocation,
               a.targetWeek, a.targetDay, a.targetStartSection, a.targetEndSection, a.targetLocation,
               a.isSuspended, a.createdAt,
               COALESCE(c.name, '') as courseName,
               COALESCE(c.courseCode, '') as courseCode,
               a.eventType as courseType,
               COALESCE(c.colorIndex, 0) as colorIndex,
               COALESCE((
                   SELECT e.projectName FROM course_events e
                   WHERE e.tableId = a.tableId
                     AND e.semesterId = a.semesterId
                     AND e.courseId = a.courseId
                     AND e.eventType = a.eventType
                     AND e.week = a.originalWeek
                     AND e.day = a.originalDay
                     AND e.startSection = a.originalStartSection
                   LIMIT 1
               ), '') as projectName
        FROM course_adjustments a
        LEFT JOIN courses c ON a.courseId = c.id
        WHERE a.tableId = :tableId AND a.semesterId = :semesterId
        ORDER BY a.targetWeek ASC, a.targetDay ASC, a.targetStartSection ASC
    """)
    fun getAllAdjustmentsWithMeta(tableId: String, semesterId: String): Flow<List<CourseAdjustmentWithMeta>>

    @Query("SELECT * FROM course_adjustments WHERE tableId = :tableId AND semesterId = :semesterId")
    fun getAdjustmentsFlow(tableId: String, semesterId: String): Flow<List<CourseAdjustment>>

    @Query("SELECT * FROM course_adjustments WHERE tableId = :tableId AND semesterId = :semesterId")
    suspend fun getAdjustmentsOnce(tableId: String, semesterId: String): List<CourseAdjustment>

    @Query("""
        SELECT * FROM course_adjustments 
        WHERE tableId = :tableId AND semesterId = :semesterId
          AND courseId = :courseId AND eventType = :eventType
          AND originalWeek = :week AND originalDay = :day AND originalStartSection = :startSection
        LIMIT 1
    """)
    suspend fun getAdjustmentForEvent(
        tableId: String,
        semesterId: String,
        courseId: String,
        eventType: String,
        week: Int,
        day: Int,
        startSection: Int
    ): CourseAdjustment?

    // 按原始或调课后生效坐标匹配对应调课记录
    @Query("""
        SELECT * FROM course_adjustments
        WHERE tableId = :tableId AND semesterId = :semesterId
          AND courseId = :courseId AND eventType = :eventType
          AND (
              (originalWeek = :week AND originalDay = :day AND originalStartSection = :startSection)
              OR (isSuspended = 0 AND targetWeek = :week AND targetDay = :day AND targetStartSection = :startSection)
          )
        LIMIT 1
    """)
    suspend fun findAdjustmentForSlot(
        tableId: String,
        semesterId: String,
        courseId: String,
        eventType: String,
        week: Int,
        day: Int,
        startSection: Int
    ): CourseAdjustment?

    @Query("SELECT * FROM course_adjustments WHERE id = :id LIMIT 1")
    suspend fun getAdjustmentById(id: Long): CourseAdjustment?

    @Transaction
    suspend fun upsertAdjustmentForEvent(adjustment: CourseAdjustment) {
        val existing = getAdjustmentForEvent(
            tableId = adjustment.tableId,
            semesterId = adjustment.semesterId,
            courseId = adjustment.courseId,
            eventType = adjustment.eventType,
            week = adjustment.originalWeek,
            day = adjustment.originalDay,
            startSection = adjustment.originalStartSection
        ) ?: if (adjustment.id > 0) getAdjustmentById(adjustment.id) else null

        if (adjustment.isNoOp()) {
            if (existing != null) {
                deleteAdjustmentById(existing.id)
            }
            return
        }

        val finalAdj = if (existing != null) adjustment.copy(id = existing.id) else adjustment
        upsertAdjustment(finalAdj)
    }

    @Transaction
    suspend fun swapAdjustments(adjA: CourseAdjustment, adjB: CourseAdjustment) {
        upsertAdjustmentForEvent(adjA.copy(isSuspended = false))
        upsertAdjustmentForEvent(adjB.copy(isSuspended = false))
    }

    @Query("DELETE FROM course_adjustments WHERE id = :id")
    suspend fun deleteAdjustmentById(id: Long)

    @Query("DELETE FROM course_adjustments WHERE id IN (:ids)")
    suspend fun deleteAdjustmentsByIds(ids: List<Long>)

    @Query("DELETE FROM course_adjustments WHERE tableId = :tableId AND semesterId = :semesterId")
    suspend fun clearAdjustmentsBySemester(tableId: String, semesterId: String)

    @Query("DELETE FROM course_adjustments WHERE tableId = :tableId")
    suspend fun clearAllAdjustments(tableId: String)
}

// 考试记录数据访问接口
@Dao
interface ExamDao {

    // 观察指定学期的考试记录
    @Query("""
        SELECT * FROM exam_records
        WHERE tableId = :tableId AND semesterId = :semesterId
        ORDER BY (examDate IS NULL) ASC, examDate ASC, startTime ASC, sequence ASC
    """)
    fun observeBySemester(tableId: String, semesterId: String): Flow<List<ExamRecord>>

    @Query("""
        SELECT * FROM exam_records
        WHERE tableId = :tableId AND semesterId = :semesterId
        ORDER BY (examDate IS NULL) ASC, examDate ASC, startTime ASC, sequence ASC
    """)
    suspend fun getBySemester(tableId: String, semesterId: String): List<ExamRecord>

    @Query("DELETE FROM exam_records WHERE tableId = :tableId AND semesterId = :semesterId")
    suspend fun clearBySemester(tableId: String, semesterId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(records: List<ExamRecord>)

    // 按学期整批替换考试记录
    @Transaction
    suspend fun replaceSemesterExams(tableId: String, semesterId: String, records: List<ExamRecord>) {
        clearBySemester(tableId, semesterId)
        if (records.isNotEmpty()) insertAll(records)
    }
}

// 课程成绩数据访问接口
@Dao
interface GradeDao {

    // 观察指定学期的课程成绩记录
    @Query("""
        SELECT * FROM course_grades
        WHERE tableId = :tableId AND semesterId = :semesterId
        ORDER BY courseName ASC, courseCode ASC
    """)
    fun observeBySemester(tableId: String, semesterId: String): Flow<List<CourseGradeRecord>>

    @Query("""
        SELECT * FROM course_grades
        WHERE tableId = :tableId AND semesterId = :semesterId
        ORDER BY courseName ASC, courseCode ASC
    """)
    suspend fun getBySemester(tableId: String, semesterId: String): List<CourseGradeRecord>

    @Query("DELETE FROM course_grades WHERE tableId = :tableId AND semesterId = :semesterId")
    suspend fun clearBySemester(tableId: String, semesterId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(records: List<CourseGradeRecord>)

    // 按学期整批替换成绩记录
    @Transaction
    suspend fun replaceSemesterGrades(tableId: String, semesterId: String, records: List<CourseGradeRecord>) {
        clearBySemester(tableId, semesterId)
        if (records.isNotEmpty()) insertAll(records)
    }
}

// 数据库 v3 -> v4 无损迁移：新增课程成绩表
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS `course_grades` (
                `id` TEXT NOT NULL,
                `tableId` TEXT NOT NULL,
                `semesterId` TEXT NOT NULL,
                `courseId` TEXT,
                `remoteGradeId` TEXT NOT NULL,
                `courseCode` TEXT NOT NULL,
                `lessonNo` TEXT NOT NULL,
                `courseName` TEXT NOT NULL,
                `category` TEXT NOT NULL,
                `credit` TEXT NOT NULL,
                `usualScore` TEXT NOT NULL,
                `finalExamScore` TEXT NOT NULL,
                `overallScore` TEXT NOT NULL,
                `makeupScore` TEXT NOT NULL,
                `finalScore` TEXT NOT NULL,
                `gpa` TEXT NOT NULL,
                `updatedAt` INTEGER NOT NULL,
                PRIMARY KEY(`id`),
                FOREIGN KEY(`tableId`) REFERENCES `course_tables`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent()
        )
        connection.execSQL(
            "CREATE INDEX IF NOT EXISTS `index_course_grades_semester` ON `course_grades` (`tableId`, `semesterId`)"
        )
    }
}

// 课表 Room 本地数据库
@Database(
    entities = [
        Semester::class,
        CourseTable::class,
        Course::class,
        CourseEvent::class,
        CourseAdjustment::class,
        ExamRecord::class,
        CourseGradeRecord::class
    ],
    version = 4,
    exportSchema = true
)
@ConstructedBy(ScheduleDatabaseConstructor::class)
abstract class ScheduleDatabase : RoomDatabase() {
    abstract fun scheduleDao(): ScheduleDao
    abstract fun examDao(): ExamDao
    abstract fun gradeDao(): GradeDao
}

// Room KMP 自动生成的跨平台数据库构造器
@Suppress("KotlinNoActualForExpect")
expect object ScheduleDatabaseConstructor : RoomDatabaseConstructor<ScheduleDatabase> {
    override fun initialize(): ScheduleDatabase
}
