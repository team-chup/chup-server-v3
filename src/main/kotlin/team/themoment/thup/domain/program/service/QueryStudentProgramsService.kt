package team.themoment.thup.domain.program.service

import org.springframework.data.repository.findByIdOrNull
import org.springframework.http.HttpStatus
import org.springframework.security.oauth2.core.user.OAuth2User
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.program.dto.StudentProgramSummaryResponse
import team.themoment.thup.domain.program.entity.ProgramJpaEntity
import team.themoment.thup.domain.program.entity.constant.ProgramRecruitmentStatus
import team.themoment.thup.domain.program.entity.constant.ProgramStatus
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
        // 모집중·마감은 시작 전인 프로그램뿐이므로, 계속 쌓이는 지난 프로그램은 쿼리에서 뺀다
        val startAfter = now.takeIf { status == ProgramRecruitmentStatus.OPEN || status == ProgramRecruitmentStatus.CLOSED }
        // 모집 상태는 저장된 상태와 현재 시각으로 정해지므로 조회한 뒤 거른다
        val programs =
            programRepository
                .findAllForStudents(ProgramStatus.CANCELLED, type, startAfter)
                .map { DisplayedProgram(it, it.recruitmentStatusAt(now)) }
                .filter { status == null || it.status == status }
        if (programs.isEmpty()) return emptyList()

        val applicationStatusByProgramId =
            programApplicationRepository
                .findAllByUserIdAndProgramIdIn(user.userId, programs.mapNotNull { it.program.id })
                .associate { it.program.id to it.status }

        return sort(programs).map { (program, _) ->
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

    // 모집중 → 마감 → 종료 순으로 보여 준다. 모집중·마감은 진행 일시가 가까운 순, 종료는 최근에 열린 순이다
    private fun sort(programs: List<DisplayedProgram>): List<DisplayedProgram> {
        val (ended, upcoming) = programs.partition { it.status == ProgramRecruitmentStatus.ENDED }
        return upcoming.sortedWith(compareBy({ it.status != ProgramRecruitmentStatus.OPEN }, { it.program.startAt })) +
            ended.sortedByDescending { it.program.startAt }
    }

    private data class DisplayedProgram(
        val program: ProgramJpaEntity,
        val status: ProgramRecruitmentStatus,
    )
}
