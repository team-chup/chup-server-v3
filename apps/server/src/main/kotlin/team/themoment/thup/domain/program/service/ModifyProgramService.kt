package team.themoment.thup.domain.program.service

import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.program.dto.ProgramResponse
import team.themoment.thup.domain.program.repository.ProgramRepository
import team.themoment.thup.domain.program.util.ProgramInputValidator
import java.time.LocalDateTime

@Service
class ModifyProgramService(
    private val programRepository: ProgramRepository,
) {
    @Transactional
    fun execute(
        programId: Long,
        title: String?,
        startAt: LocalDateTime?,
        capacity: Int?,
    ): ProgramResponse {
        // 수정 중에 신청이 들어와 정원보다 신청 인원이 많아지지 않도록 신청과 같은 잠금을 건다
        val program =
            programRepository.findByIdForUpdate(programId)
                ?: throw ExpectedException("프로그램을 찾을 수 없습니다.", HttpStatus.NOT_FOUND)

        val input = ProgramInputValidator.validate(title, startAt, capacity, program.enrolledCount)
        program.update(input.title, input.startAt, input.capacity)

        return ProgramResponse.from(program)
    }
}
