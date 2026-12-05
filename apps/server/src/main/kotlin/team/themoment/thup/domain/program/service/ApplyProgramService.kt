package team.themoment.thup.domain.program.service

import org.springframework.data.repository.findByIdOrNull
import org.springframework.http.HttpStatus
import org.springframework.security.oauth2.core.user.OAuth2User
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.program.dto.StudentProgramResponse
import team.themoment.thup.domain.program.entity.ProgramApplicationJpaEntity
import team.themoment.thup.domain.program.repository.ProgramApplicationRepository
import team.themoment.thup.domain.program.repository.ProgramRepository
import team.themoment.thup.domain.user.repository.UserRepository
import team.themoment.thup.global.security.userId
import team.themoment.thup.global.time.AppTimeZone
import java.time.LocalDateTime

@Service
class ApplyProgramService(
    private val programRepository: ProgramRepository,
    private val programApplicationRepository: ProgramApplicationRepository,
    private val userRepository: UserRepository,
) {
    @Transactional
    fun execute(
        user: OAuth2User,
        programId: Long,
    ): StudentProgramResponse {
        val userId = user.userId

        // 정원 확인과 신청 인원 증가 사이에 다른 신청이 끼어들지 않도록 잠근 뒤 확인한다
        val program =
            programRepository.findByIdForUpdate(programId)
                ?: throw ExpectedException("프로그램을 찾을 수 없습니다.", HttpStatus.NOT_FOUND)

        if (!program.startAt.isAfter(LocalDateTime.now(AppTimeZone.KST))) {
            throw ExpectedException("이미 시작한 프로그램입니다.", HttpStatus.CONFLICT)
        }
        if (programApplicationRepository.existsByProgramIdAndUserId(programId, userId)) {
            throw ExpectedException("이미 신청한 프로그램입니다.", HttpStatus.CONFLICT)
        }
        if (program.isFull) {
            throw ExpectedException("정원이 마감된 프로그램입니다.", HttpStatus.CONFLICT)
        }

        val foundUser =
            userRepository.findByIdOrNull(userId)
                ?: throw ExpectedException("사용자를 찾을 수 없습니다.", HttpStatus.NOT_FOUND)

        programApplicationRepository.save(ProgramApplicationJpaEntity(program = program, user = foundUser))
        program.increaseEnrolledCount()

        return StudentProgramResponse.from(program, applied = true)
    }
}
