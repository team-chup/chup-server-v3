package team.themoment.thup.domain.program.service

import org.springframework.data.domain.Limit
import org.springframework.data.repository.findByIdOrNull
import org.springframework.http.HttpStatus
import org.springframework.security.oauth2.core.user.OAuth2User
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.program.dto.StudentProgramSummaryResponse
import team.themoment.thup.domain.program.entity.ProgramJpaEntity
import team.themoment.thup.domain.program.entity.constant.ProgramRecruitmentStatus
import team.themoment.thup.domain.program.entity.constant.ProgramType
import team.themoment.thup.domain.program.repository.ProgramApplicationRepository
import team.themoment.thup.domain.program.repository.ProgramRepository
import team.themoment.thup.domain.user.entity.constant.Role
import team.themoment.thup.domain.user.repository.UserRepository
import team.themoment.thup.global.security.userId
import java.time.Clock
import java.time.LocalDateTime

@Service
class QueryStudentProgramsService(
    private val programRepository: ProgramRepository,
    private val programApplicationRepository: ProgramApplicationRepository,
    private val userRepository: UserRepository,
    private val clock: Clock,
) {
    @Transactional(readOnly = true)
    fun execute(
        user: OAuth2User,
        type: ProgramType?,
        status: ProgramRecruitmentStatus?,
    ): List<StudentProgramSummaryResponse> {
        val student =
            userRepository.findByIdOrNull(user.userId)
                ?: throw ExpectedException("사용자를 찾을 수 없습니다.", HttpStatus.NOT_FOUND)

        val now = LocalDateTime.now(clock)
        val programs = findUpcoming(type, status, now) + findEnded(type, status, now)
        if (programs.isEmpty()) return emptyList()

        val applicationStatusByProgramId =
            programApplicationRepository
                .findAllByUserIdAndProgramIdIn(user.userId, programs.mapNotNull { it.id })
                .associate { it.program.id to it.status }

        return programs.map { program ->
            val applicationStatus = applicationStatusByProgramId[program.id]
            val eligible = program.isTargetGrade(student.grade)
            // 신청 API의 검사 조건과 같게 맞춘다
            val applicable =
                student.role == Role.STUDENT &&
                    eligible &&
                    applicationStatus == null &&
                    !program.isFull &&
                    program.acceptsApplicationsAt(now)
            StudentProgramSummaryResponse.of(program, now, eligible, applicable, applicationStatus)
        }
    }

    // 모집중 → 마감 순으로, 같은 상태끼리는 진행 일시가 가까운 순으로 보여 준다
    private fun findUpcoming(
        type: ProgramType?,
        status: ProgramRecruitmentStatus?,
        now: LocalDateTime,
    ): List<ProgramJpaEntity> {
        if (status == ProgramRecruitmentStatus.ENDED) return emptyList()
        // 모집중과 마감은 저장된 상태와 현재 시각으로 정해지므로 조회한 뒤 나눈다
        return programRepository
            .findAllUpcomingForStudents(type, now)
            .filter { status == null || it.recruitmentStatusAt(now) == status }
            .sortedWith(compareBy({ it.recruitmentStatusAt(now) != ProgramRecruitmentStatus.OPEN }, { it.startAt }))
    }

    // 종료된 프로그램은 계속 쌓이므로 최근에 열린 것부터 일정 개수만 보여 준다
    private fun findEnded(
        type: ProgramType?,
        status: ProgramRecruitmentStatus?,
        now: LocalDateTime,
    ): List<ProgramJpaEntity> {
        if (status != null && status != ProgramRecruitmentStatus.ENDED) return emptyList()
        return programRepository.findRecentEndedForStudents(type, now, Limit.of(ENDED_PROGRAM_LIMIT))
    }

    companion object {
        private const val ENDED_PROGRAM_LIMIT = 50
    }
}
