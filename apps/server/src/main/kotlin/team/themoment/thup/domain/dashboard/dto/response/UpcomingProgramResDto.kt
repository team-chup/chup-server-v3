package team.themoment.thup.domain.dashboard.dto.response

import com.fasterxml.jackson.annotation.JsonProperty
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
    // 로그인한 학생의 신청 여부
    val applied: Boolean,
)
