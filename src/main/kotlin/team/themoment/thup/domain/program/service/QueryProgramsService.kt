package team.themoment.thup.domain.program.service

import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.thup.domain.program.dto.ProgramResponse
import team.themoment.thup.domain.program.repository.ProgramRepository

@Service
class QueryProgramsService(
    private val programRepository: ProgramRepository,
) {
    @Transactional(readOnly = true)
    fun execute(): List<ProgramResponse> = programRepository.findAllByOrderByStartAtDesc().map(ProgramResponse::from)
}
