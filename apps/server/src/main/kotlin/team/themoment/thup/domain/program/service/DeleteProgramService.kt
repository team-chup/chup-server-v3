package team.themoment.thup.domain.program.service

import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.program.repository.ProgramApplicationRepository
import team.themoment.thup.domain.program.repository.ProgramRepository

@Service
class DeleteProgramService(
    private val programRepository: ProgramRepository,
    private val programApplicationRepository: ProgramApplicationRepository,
) {
    @Transactional
    fun execute(programId: Long) {
        // 삭제 판단 중에 신청이 들어오지 않도록 신청과 같은 잠금을 건다
        val program =
            programRepository.findByIdForUpdate(programId)
                ?: throw ExpectedException("프로그램을 찾을 수 없습니다.", HttpStatus.NOT_FOUND)

        // 신청자가 있으면 신청 내역을 보존하기 위해 지우지 않고 취소 상태로 바꾼다
        if (programApplicationRepository.existsByProgramId(programId)) {
            program.cancel()
            return
        }
        programRepository.delete(program)
    }
}
