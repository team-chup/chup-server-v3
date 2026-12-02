package team.themoment.thup.domain.program.service

import org.springframework.data.repository.findByIdOrNull
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.program.repository.ProgramRepository

@Service
class DeleteProgramService(
    private val programRepository: ProgramRepository,
) {
    @Transactional
    fun execute(programId: Long) {
        val program =
            programRepository.findByIdOrNull(programId)
                ?: throw ExpectedException("프로그램을 찾을 수 없습니다.", HttpStatus.NOT_FOUND)
        programRepository.delete(program)
    }
}
