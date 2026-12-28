package team.themoment.thup.domain.program.service

import org.springframework.http.HttpStatus
import org.springframework.security.oauth2.core.user.OAuth2User
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.program.dto.StudentProgramResponse
import team.themoment.thup.domain.program.entity.constant.ProgramApplicationStatus
import team.themoment.thup.domain.program.entity.constant.ProgramStatus
import team.themoment.thup.domain.program.repository.ProgramApplicationRepository
import team.themoment.thup.domain.program.repository.ProgramRepository
import team.themoment.thup.global.security.userId
import team.themoment.thup.global.time.AppTimeZone
import java.time.LocalDateTime

@Service
class CancelProgramApplicationService(
    private val programRepository: ProgramRepository,
    private val programApplicationRepository: ProgramApplicationRepository,
    private val enrollment: ProgramEnrollment,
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

        // 취소된 프로그램의 신청 내역은 기록으로 보존한다
        if (program.isCancelled) {
            throw ExpectedException("취소된 프로그램입니다.", HttpStatus.CONFLICT)
        }
        if (program.status == ProgramStatus.ENDED || !program.allowsCancellationAt(LocalDateTime.now(AppTimeZone.KST))) {
            throw ExpectedException("신청 마감 이후에는 신청을 취소할 수 없습니다.", HttpStatus.CONFLICT)
        }

        // 이미 취소한 신청은 없는 것으로 본다
        val application =
            programApplicationRepository
                .findByProgramIdAndUserId(programId, userId)
                ?.takeUnless { it.status == ProgramApplicationStatus.CANCELLED }
                ?: throw ExpectedException("신청 내역을 찾을 수 없습니다.", HttpStatus.NOT_FOUND)

        // 미선발 신청을 취소하면 다시 신청할 수 있게 되므로 취소를 막는다
        if (application.status == ProgramApplicationStatus.REJECTED) {
            throw ExpectedException("선발되지 않은 신청은 취소할 수 없습니다.", HttpStatus.CONFLICT)
        }

        // 신청 내역은 지우지 않고 취소 상태로 남긴다. 정원에는 확정된 신청만 반영돼 있다
        val wasConfirmed = application.status == ProgramApplicationStatus.CONFIRMED
        application.cancel()
        if (wasConfirmed) {
            program.unenroll()
            // 빈 자리는 대기 신청자에게 신청 순으로 넘긴다
            enrollment.promoteWaitlisted(program)
        }

        return StudentProgramResponse.from(program, applicationStatus = null)
    }
}
