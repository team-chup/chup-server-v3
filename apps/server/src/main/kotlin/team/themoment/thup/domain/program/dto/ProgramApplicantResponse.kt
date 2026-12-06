package team.themoment.thup.domain.program.dto

import team.themoment.thup.domain.program.entity.ProgramApplicationJpaEntity
import java.time.LocalDateTime

data class ProgramApplicantResponse(
    val id: Long?,
    val userId: Long?,
    val name: String,
    val studentId: String?,
    val email: String,
    val phoneNumber: String?,
    val appliedAt: LocalDateTime?,
) {
    companion object {
        fun from(application: ProgramApplicationJpaEntity): ProgramApplicantResponse {
            val user = application.user
            return ProgramApplicantResponse(
                id = application.id,
                userId = user.id,
                name = user.name,
                studentId = user.studentId,
                email = user.email,
                phoneNumber = user.phoneNumber,
                appliedAt = application.appliedAt,
            )
        }
    }
}
