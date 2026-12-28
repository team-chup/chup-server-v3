package team.themoment.thup.domain.program.service

import org.springframework.security.oauth2.core.user.OAuth2User
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.thup.domain.program.dto.MyProgramApplicationResponse
import team.themoment.thup.domain.program.repository.ProgramApplicationRepository
import team.themoment.thup.global.security.userId

@Service
class QueryMyProgramApplicationsService(
    private val programApplicationRepository: ProgramApplicationRepository,
) {
    @Transactional(readOnly = true)
    fun execute(user: OAuth2User): List<MyProgramApplicationResponse> =
        programApplicationRepository.findAllWithProgramByUserId(user.userId).map(MyProgramApplicationResponse::from)
}
