package team.themoment.thup.domain.program.service

import org.springframework.security.oauth2.core.user.OAuth2User
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.thup.domain.program.dto.StudentProgramResponse
import team.themoment.thup.domain.program.entity.constant.ProgramStatus
import team.themoment.thup.domain.program.repository.ProgramApplicationRepository
import team.themoment.thup.domain.program.repository.ProgramRepository
import team.themoment.thup.global.security.userId
import team.themoment.thup.global.time.AppTimeZone
import java.time.LocalDateTime

@Service
class QueryUpcomingProgramsService(
    private val programRepository: ProgramRepository,
    private val programApplicationRepository: ProgramApplicationRepository,
) {
    @Transactional(readOnly = true)
    fun execute(user: OAuth2User): List<StudentProgramResponse> {
        val programs =
            programRepository.findAllByStatusAndStartAtGreaterThanEqualOrderByStartAtAsc(
                ProgramStatus.OPEN,
                LocalDateTime.now(AppTimeZone.KST),
            )
        if (programs.isEmpty()) return emptyList()

        val applicationStatusByProgramId =
            programApplicationRepository
                .findAllByUserIdAndProgramIdIn(user.userId, programs.mapNotNull { it.id })
                .associate { it.program.id to it.status }
        return programs.map { StudentProgramResponse.from(it, applicationStatus = applicationStatusByProgramId[it.id]) }
    }
}
