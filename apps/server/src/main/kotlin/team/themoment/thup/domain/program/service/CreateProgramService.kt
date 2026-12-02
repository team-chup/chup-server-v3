package team.themoment.thup.domain.program.service

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.thup.domain.program.dto.ProgramResponse
import team.themoment.thup.domain.program.entity.ProgramJpaEntity
import team.themoment.thup.domain.program.repository.ProgramRepository
import team.themoment.thup.domain.program.util.ProgramInputValidator
import java.time.LocalDateTime

@Service
class CreateProgramService(
    private val programRepository: ProgramRepository,
) {
    @Transactional
    fun execute(
        title: String?,
        startAt: LocalDateTime?,
        capacity: Int?,
        enrolledCount: Int?,
    ): ProgramResponse {
        val input = ProgramInputValidator.validate(title, startAt, capacity, enrolledCount ?: 0)

        val saved =
            programRepository.save(
                ProgramJpaEntity(
                    title = input.title,
                    startAt = input.startAt,
                    capacity = input.capacity,
                    enrolledCount = input.enrolledCount,
                ),
            )
        return ProgramResponse.from(saved)
    }
}
