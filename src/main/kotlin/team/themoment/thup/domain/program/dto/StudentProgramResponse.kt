package team.themoment.thup.domain.program.dto

import team.themoment.thup.domain.program.entity.ProgramJpaEntity
import team.themoment.thup.domain.program.entity.constant.ProgramApplicationStatus
import team.themoment.thup.domain.program.entity.constant.ProgramSelectionType
import team.themoment.thup.domain.program.entity.constant.ProgramStatus
import team.themoment.thup.domain.program.entity.constant.ProgramType
import java.time.LocalDateTime

data class StudentProgramResponse(
    val id: Long?,
    val title: String,
    val startAt: LocalDateTime,
    val capacity: Int,
    // 확정된 신청 인원. 대기 신청은 포함하지 않는다
    val enrolledCount: Int,
    val remainingSeats: Int,
    // 로그인한 학생의 신청 여부. 취소한 신청은 신청하지 않은 것으로 본다
    val applied: Boolean,
    val applicationStatus: ProgramApplicationStatus?,
    val status: ProgramStatus,
    val selectionType: ProgramSelectionType,
    val applicationStartAt: LocalDateTime?,
    val applicationEndAt: LocalDateTime?,
    val type: ProgramType?,
    val description: String?,
    val speaker: String?,
    val relatedCompany: String?,
    val location: String?,
    val targetGrades: List<Int>,
    val attachments: List<ProgramAttachmentResponse>,
) {
    companion object {
        fun from(
            program: ProgramJpaEntity,
            applicationStatus: ProgramApplicationStatus?,
            attachments: List<ProgramAttachmentResponse> = emptyList(),
        ): StudentProgramResponse =
            StudentProgramResponse(
                id = program.id,
                title = program.title,
                startAt = program.startAt,
                capacity = program.capacity,
                enrolledCount = program.enrolledCount,
                remainingSeats = program.remainingSeats,
                applied = applicationStatus != null,
                applicationStatus = applicationStatus,
                status = program.status,
                selectionType = program.selectionType,
                applicationStartAt = program.details.applicationStartAt,
                applicationEndAt = program.details.applicationEndAt,
                type = program.details.type,
                description = program.details.description,
                speaker = program.details.speaker,
                relatedCompany = program.details.relatedCompany,
                location = program.details.location,
                targetGrades = program.details.targetGrades.orEmpty(),
                attachments = attachments,
            )
    }
}
