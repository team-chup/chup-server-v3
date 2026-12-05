package team.themoment.thup.domain.program.dto

import team.themoment.thup.domain.program.entity.ProgramAttachmentJpaEntity

data class ProgramAttachmentResponse(
    val id: Long?,
    val fileName: String,
    val fileSize: Long,
) {
    companion object {
        fun from(attachment: ProgramAttachmentJpaEntity): ProgramAttachmentResponse =
            ProgramAttachmentResponse(attachment.id, attachment.fileName, attachment.fileSize)
    }
}
