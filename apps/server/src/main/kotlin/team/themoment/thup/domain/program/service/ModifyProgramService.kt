package team.themoment.thup.domain.program.service

import org.springframework.data.repository.findByIdOrNull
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
        enrolledCount: Int?,
    ): ProgramResponse {
        val program =
            programRepository.findByIdOrNull(programId)
                ?: throw ExpectedException("프로그램을 찾을 수 없습니다.", HttpStatus.NOT_FOUND)

        // 신청 인원을 생략하면 0으로 덮어쓰지 않고 기존 값을 유지한다
        val input = ProgramInputValidator.validate(title, startAt, capacity, enrolledCount ?: program.enrolledCount)
        program.update(input.title, input.startAt, input.capacity, input.enrolledCount)

        return ProgramResponse.from(program)
    }
}
