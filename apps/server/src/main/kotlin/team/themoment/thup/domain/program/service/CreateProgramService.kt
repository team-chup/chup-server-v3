package team.themoment.thup.domain.program.service

import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.program.dto.ProgramResponse
import team.themoment.thup.domain.program.entity.ProgramJpaEntity
import team.themoment.thup.domain.program.entity.constant.ProgramSelectionType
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
        selectionType: ProgramSelectionType?,
    ): ProgramResponse {
        val input = ProgramInputValidator.validate(title, startAt, capacity)
        if (selectionType == null) {
            throw ExpectedException("선발 방식을 선택해야 합니다.", HttpStatus.BAD_REQUEST)
        }

        val saved =
            programRepository.save(
                ProgramJpaEntity(
                    title = input.title,
                    startAt = input.startAt,
                    capacity = input.capacity,
                    selectionType = selectionType,
                ),
            )
        return ProgramResponse.from(saved)
    }
}
