package team.themoment.thup.domain.program.dto

import team.themoment.thup.domain.program.entity.ProgramJpaEntity
import team.themoment.thup.domain.program.entity.constant.ProgramApplicationStatus
import team.themoment.thup.domain.program.entity.constant.ProgramStatus
import team.themoment.thup.domain.program.entity.constant.ProgramType
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

data class StudentProgramSummaryResponse(
    val id: Long?,
    val title: String,
    val type: ProgramType?,
    val startAt: LocalDateTime,
    val location: String?,
    // 신청 마감 시각. 따로 정하지 않았으면 프로그램 시작 시각이다
    val applicationDeadline: LocalDateTime,
    // 신청 마감까지 남은 일수(KST 날짜 기준, 마감 당일은 0). 모집중이 아니면 null
    val applicationDDay: Long?,
    val capacity: Int,
    val remainingSeats: Int,
    // 학생 기준 모집 상태(OPEN 모집중 / CLOSED 마감 / ENDED 종료)
    val status: ProgramStatus,
    // 비어 있으면 전체 학년 대상
    val targetGrades: List<Int>,
    // 로그인한 학생이 대상 학년인지. false면 신청 불가로 표시한다
    val eligible: Boolean,
    // 지금 신청할 수 있는지(모집 기간, 대상 학년, 남은 자리, 신청 여부를 모두 반영)
    val applicable: Boolean,
    val applied: Boolean,
    val applicationStatus: ProgramApplicationStatus?,
) {
    companion object {
        fun of(
            program: ProgramJpaEntity,
            now: LocalDateTime,
            eligible: Boolean,
            applicable: Boolean,
            applicationStatus: ProgramApplicationStatus?,
        ): StudentProgramSummaryResponse {
            val status = program.displayStatusAt(now)
            val deadline = program.applicationDeadline
            return StudentProgramSummaryResponse(
                id = program.id,
                title = program.title,
                type = program.details.type,
                startAt = program.startAt,
                location = program.details.location,
                applicationDeadline = deadline,
                applicationDDay =
                    if (status == ProgramStatus.OPEN) ChronoUnit.DAYS.between(now.toLocalDate(), deadline.toLocalDate()) else null,
                capacity = program.capacity,
                remainingSeats = program.remainingSeats,
                status = status,
                targetGrades = program.details.targetGrades.orEmpty(),
                eligible = eligible,
                applicable = applicable,
                applied = applicationStatus != null,
                applicationStatus = applicationStatus,
            )
        }
    }
}
