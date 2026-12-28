package team.themoment.thup.domain.program.service

import org.springframework.data.repository.findByIdOrNull
import org.springframework.http.HttpStatus
import org.springframework.security.oauth2.core.user.OAuth2User
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.program.dto.StudentProgramResponse
import team.themoment.thup.domain.program.entity.constant.ProgramApplicationStatus
import team.themoment.thup.domain.program.entity.constant.ProgramSelectionType
import team.themoment.thup.domain.program.repository.ProgramRepository
import team.themoment.thup.domain.user.entity.constant.Role
import team.themoment.thup.domain.user.repository.UserRepository
import team.themoment.thup.global.security.userId
import team.themoment.thup.global.time.AppTimeZone
import java.time.LocalDateTime

@Service
class ApplyProgramService(
    private val programRepository: ProgramRepository,
    private val enrollment: ProgramEnrollment,
    private val userRepository: UserRepository,
) {
    @Transactional
    fun execute(
        user: OAuth2User,
        programId: Long,
    ): StudentProgramResponse {
        val userId = user.userId

        val foundUser =
            userRepository.findByIdOrNull(userId)
                ?: throw ExpectedException("사용자를 찾을 수 없습니다.", HttpStatus.NOT_FOUND)
        if (foundUser.role != Role.STUDENT) {
            throw ExpectedException("학생만 프로그램을 신청할 수 있습니다.", HttpStatus.BAD_REQUEST)
        }

        // 정원 확인과 신청 인원 증가 사이에 다른 신청이 끼어들지 않도록 잠근 뒤 확인한다
        val program =
            programRepository.findByIdForUpdate(programId)
                ?: throw ExpectedException("프로그램을 찾을 수 없습니다.", HttpStatus.NOT_FOUND)

        val now = LocalDateTime.now(AppTimeZone.KST)
        if (program.isCancelled) {
            throw ExpectedException("취소된 프로그램입니다.", HttpStatus.CONFLICT)
        }
        if (!program.startAt.isAfter(now)) {
            throw ExpectedException("이미 시작한 프로그램입니다.", HttpStatus.CONFLICT)
        }
        if (!program.acceptsApplicationsAt(now)) {
            throw ExpectedException("현재 신청할 수 없는 프로그램입니다.", HttpStatus.CONFLICT)
        }

        // 선착순은 신청 즉시 확정해 정원에 반영하고, 정원이 차면 대기 신청으로 받는다.
        // 검토 후 선발은 관리자가 확정할 때까지 검토 대기로 둔다
        val status =
            when (program.selectionType) {
                ProgramSelectionType.FIRST_COME ->
                    if (program.isFull) ProgramApplicationStatus.WAITLISTED else ProgramApplicationStatus.CONFIRMED
                ProgramSelectionType.REVIEW -> ProgramApplicationStatus.PENDING
            }
        enrollment.register(program, foundUser, status)

        return StudentProgramResponse.from(program, applicationStatus = status)
    }
}
