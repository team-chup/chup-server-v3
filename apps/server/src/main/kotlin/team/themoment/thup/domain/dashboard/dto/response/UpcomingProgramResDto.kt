package team.themoment.thup.domain.dashboard.dto.response

import com.fasterxml.jackson.annotation.JsonProperty
import team.themoment.thup.domain.program.entity.constant.ProgramApplicationStatus
import team.themoment.thup.domain.program.entity.constant.ProgramSelectionType
import java.time.LocalDateTime

data class UpcomingProgramResDto(
    val id: Long?,
    val title: String,
    val startAt: LocalDateTime,
    // RecommendedJobResDto와 같은 이유로 "dday"가 아닌 "dDay" 키를 명시한다
    @get:JsonProperty("dDay")
    val dDay: Long,
    val capacity: Int,
    val remainingSeats: Int,
    val selectionType: ProgramSelectionType,
    // 로그인한 학생의 신청 여부
    val applied: Boolean,
    // 로그인한 학생의 신청 상태. 신청하지 않았으면 null
    val applicationStatus: ProgramApplicationStatus?,
)
