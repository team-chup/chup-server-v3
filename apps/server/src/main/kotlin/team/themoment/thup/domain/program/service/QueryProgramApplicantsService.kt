package team.themoment.thup.domain.program.service

import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.program.dto.ProgramApplicantResponse
import team.themoment.thup.domain.program.repository.ProgramApplicationRepository
import team.themoment.thup.domain.program.repository.ProgramRepository

@Service
class QueryProgramApplicantsService(
    private val programRepository: ProgramRepository,
    private val programApplicationRepository: ProgramApplicationRepository,
) {
    @Transactional(readOnly = true)
    fun execute(programId: Long): List<ProgramApplicantResponse> {
        if (!programRepository.existsById(programId)) {
            throw ExpectedException("프로그램을 찾을 수 없습니다.", HttpStatus.NOT_FOUND)
        }
        return programApplicationRepository.findAllWithUserByProgramId(programId).map(ProgramApplicantResponse::from)
    }
}
