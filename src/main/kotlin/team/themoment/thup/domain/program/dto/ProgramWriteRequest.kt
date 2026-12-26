package team.themoment.thup.domain.program.dto

import org.springframework.http.HttpStatus
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.program.entity.ProgramDetails
import team.themoment.thup.domain.program.entity.constant.ProgramSelectionType
import team.themoment.thup.domain.program.entity.constant.ProgramType
import java.time.LocalDateTime

data class ProgramWriteRequest(
    val title: String? = null,
    val startAt: LocalDateTime? = null,
    val capacity: Int? = null,
    val type: ProgramType? = null,
    val description: String? = null,
    val speaker: String? = null,
    val relatedCompany: String? = null,
    val location: String? = null,
    val applicationStartAt: LocalDateTime? = null,
    val applicationEndAt: LocalDateTime? = null,
    val targetGrades: Set<Int>? = null,
    val selectionType: ProgramSelectionType? = null,
    val removeAttachmentIds: Set<Long> = emptySet(),
) {
    fun details(
        startAt: LocalDateTime,
        previous: ProgramDetails = ProgramDetails(),
    ): ProgramDetails {
        val opensAt = applicationStartAt ?: previous.applicationStartAt
        val closesAt = applicationEndAt ?: previous.applicationEndAt
        if ((opensAt == null) != (closesAt == null) ||
            opensAt != null &&
            closesAt != null &&
            (!opensAt.isBefore(closesAt) || closesAt.isAfter(startAt))
        ) {
            throw ExpectedException("신청 시작·마감 시각은 프로그램 시작 전까지의 유효한 기간이어야 합니다.", HttpStatus.BAD_REQUEST)
        }
        if (targetGrades?.any { it !in 1..3 } == true) {
            throw ExpectedException("대상 학년은 1~3학년이어야 합니다.", HttpStatus.BAD_REQUEST)
        }
        return ProgramDetails(
            type = type ?: previous.type,
            description = text(description, previous.description, 4000),
            speaker = text(speaker, previous.speaker, 100),
            relatedCompany = text(relatedCompany, previous.relatedCompany, 100),
            location = text(location, previous.location, 200),
            applicationStartAt = opensAt,
            applicationEndAt = closesAt,
            targetGrades =
                if (targetGrades == null) {
                    previous.targetGrades
                } else {
                    targetGrades.sorted().takeIf { it.isNotEmpty() }
                },
        )
    }

    private fun text(
        value: String?,
        previous: String?,
        maxLength: Int,
    ): String? {
        val trimmed = value?.trim() ?: return previous
        if (trimmed.length > maxLength) {
            throw ExpectedException("프로그램 입력 항목은 ${maxLength}자 이하여야 합니다.", HttpStatus.BAD_REQUEST)
        }
        return trimmed.ifEmpty { null }
    }
}
