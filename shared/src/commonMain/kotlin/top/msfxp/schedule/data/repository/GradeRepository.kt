package top.msfxp.schedule.data.repository

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import top.msfxp.schedule.data.db.GradeDao
import top.msfxp.schedule.data.model.CourseGradeRecord

// 课程成绩数据仓库
class GradeRepository(
    private val gradeDao: GradeDao,
    private val scheduleRepository: ScheduleRepository
) {

    // 观察当前学期课程成绩列表
    @OptIn(ExperimentalCoroutinesApi::class)
    val currentSemesterGradesFlow: Flow<List<CourseGradeRecord>> = combine(
        scheduleRepository.defaultTableFlow,
        scheduleRepository.currentSemesterFlow
    ) { table, semester ->
        table?.id to semester?.id
    }.distinctUntilChanged().flatMapLatest { (tableId, semesterId) ->
        if (tableId != null && semesterId != null) {
            gradeDao.observeBySemester(tableId, semesterId)
        } else {
            flowOf(emptyList())
        }
    }

    // 提取指定学期成绩记录
    suspend fun getGradesOnce(tableId: String, semesterId: String): List<CourseGradeRecord> {
        return gradeDao.getBySemester(tableId, semesterId)
    }

    // 按学期整批替换成绩记录
    suspend fun replaceSemesterGrades(tableId: String, semesterId: String, records: List<CourseGradeRecord>) {
        gradeDao.replaceSemesterGrades(tableId, semesterId, records)
    }
}
