package team.themoment.thup.domain.program.service

import org.springframework.http.HttpStatus
import org.springframework.security.oauth2.core.user.OAuth2User
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.program.dto.StudentProgramResponse
import team.themoment.thup.domain.program.repository.ProgramApplicationRepository
import team.themoment.thup.domain.program.repository.ProgramRepository
import team.themoment.thup.global.security.userId
import team.themoment.thup.global.time.AppTimeZone
import java.time.LocalDateTime

@Service
class CancelProgramApplicationService(
    private val programRepository: ProgramRepository,
    private val programApplicationRepository: ProgramApplicationRepository,
) {
    @Transactional
    fun execute(
        user: OAuth2User,
        programId: Long,
    ): StudentProgramResponse {
        val userId = user.userId

        val program =
            programRepository.findByIdForUpdate(programId)
                ?: throw ExpectedException("프로그램을 찾을 수 없습니다.", HttpStatus.NOT_FOUND)

        if (!program.startAt.isAfter(LocalDateTime.now(AppTimeZone.KST))) {
            throw ExpectedException("이미 시작한 프로그램은 취소할 수 없습니다.", HttpStatus.CONFLICT)
        }

        val application =
            programApplicationRepository.findByProgramIdAndUserId(programId, userId)
                ?: throw ExpectedException("신청 내역을 찾을 수 없습니다.", HttpStatus.NOT_FOUND)

        programApplicationRepository.delete(application)
        program.decreaseEnrolledCount()

        return StudentProgramResponse.from(program, applied = false)
    }
}
