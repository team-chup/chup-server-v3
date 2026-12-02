package team.themoment.thup.domain.program.util

import org.springframework.http.HttpStatus
import team.themoment.sdk.exception.ExpectedException
import java.time.LocalDateTime

/**
 * 프로그램 등록·수정 요청 값을 검증한다.
 * 요청 DTO 필드가 모두 nullable이라 누락 값도 여기서 400으로 거른다.
 */
object ProgramInputValidator {
    const val MAX_TITLE_LENGTH = 100

    data class ValidInput(
        val title: String,
        val startAt: LocalDateTime,
        val capacity: Int,
        val enrolledCount: Int,
    )

    fun validate(
        title: String?,
        startAt: LocalDateTime?,
        capacity: Int?,
        enrolledCount: Int,
    ): ValidInput {
        val trimmedTitle = title?.trim()
        if (trimmedTitle.isNullOrEmpty()) {
            throw ExpectedException("프로그램 제목을 입력해야 합니다.", HttpStatus.BAD_REQUEST)
        }
        if (trimmedTitle.length > MAX_TITLE_LENGTH) {
            throw ExpectedException("프로그램 제목은 ${MAX_TITLE_LENGTH}자 이하로 입력해야 합니다.", HttpStatus.BAD_REQUEST)
        }
        if (startAt == null) {
            throw ExpectedException("프로그램 일시를 입력해야 합니다.", HttpStatus.BAD_REQUEST)
        }
        if (capacity == null || capacity < 1) {
            throw ExpectedException("정원은 1명 이상이어야 합니다.", HttpStatus.BAD_REQUEST)
        }
        if (enrolledCount < 0 || enrolledCount > capacity) {
            throw ExpectedException("신청 인원은 0명 이상, 정원 이하여야 합니다.", HttpStatus.BAD_REQUEST)
        }
        return ValidInput(trimmedTitle, startAt, capacity, enrolledCount)
    }
}
