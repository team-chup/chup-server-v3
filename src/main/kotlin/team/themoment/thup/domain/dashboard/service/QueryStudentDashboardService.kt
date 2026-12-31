package team.themoment.thup.domain.dashboard.service

import org.springframework.data.domain.Limit
import org.springframework.security.oauth2.core.user.OAuth2User
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.thup.domain.application.entity.constant.ApplicationStatus
import team.themoment.thup.domain.application.repository.ApplicationRepository
import team.themoment.thup.domain.dashboard.dto.response.RecommendedJobResDto
import team.themoment.thup.domain.dashboard.dto.response.StudentDashboardResDto
import team.themoment.thup.domain.dashboard.dto.response.UpcomingProgramResDto
import team.themoment.thup.domain.job.entity.constant.JobPostingStatus
import team.themoment.thup.domain.job.repository.JobPostingRepository
import team.themoment.thup.domain.program.entity.constant.ProgramStatus
import team.themoment.thup.domain.program.repository.ProgramApplicationRepository
import team.themoment.thup.domain.program.repository.ProgramRepository
import team.themoment.thup.global.security.userId
import team.themoment.thup.global.time.AppTimeZone
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

@Service
class QueryStudentDashboardService(
    private val jobPostingRepository: JobPostingRepository,
    private val applicationRepository: ApplicationRepository,
    private val programRepository: ProgramRepository,
    private val programApplicationRepository: ProgramApplicationRepository,
) {
    @Transactional(readOnly = true)
    fun execute(user: OAuth2User): StudentDashboardResDto {
        val userId = user.userId
        // JVM 기본 시간대가 UTC라 D-day가 하루 어긋나지 않도록 한국 시간 기준으로 계산한다
        val now = LocalDateTime.now(AppTimeZone.KST)
        val today = now.toLocalDate()

        val openJobs = jobPostingRepository.countByStatusAndVisibleTrue(JobPostingStatus.RECRUITING)
        val myApplications = applicationRepository.countByUserId(userId)
        val passed = applicationRepository.countByUserIdAndStatus(userId, ApplicationStatus.PASSED)

        val appliedJobPostingIds = applicationRepository.findJobPostingIdsByUserId(userId).toSet()
        val recommendedJobs =
            jobPostingRepository
                .findAllByStatusAndVisibleTrueOrderByRecruitEndAsc(JobPostingStatus.RECRUITING)
                .asSequence()
                .filter { it.id !in appliedJobPostingIds }
                .take(RECOMMENDED_JOB_LIMIT)
                .map { job ->
                    RecommendedJobResDto(
                        id = job.id,
                        companyName = job.companyName,
                        companyType = job.companyType,
                        dDay = ChronoUnit.DAYS.between(today, job.recruitEnd),
                    )
                }.toList()

        val programs =
            programRepository.findAllByStatusAndStartAtGreaterThanEqualOrderByStartAtAsc(
                ProgramStatus.OPEN,
                now,
                Limit.of(UPCOMING_PROGRAM_LIMIT),
            )
        val applicationStatusByProgramId =
            if (programs.isEmpty()) {
                emptyMap()
            } else {
                programApplicationRepository
                    .findAllByUserIdAndProgramIdIn(userId, programs.mapNotNull { it.id })
                    .associate { it.program.id to it.status }
            }
        val upcomingPrograms =
            programs
                .map { program ->
                    UpcomingProgramResDto(
                        id = program.id,
                        title = program.title,
                        startAt = program.startAt,
                        dDay = ChronoUnit.DAYS.between(today, program.startAt.toLocalDate()),
                        capacity = program.capacity,
                        remainingSeats = program.remainingSeats,
                        selectionType = program.selectionType,
                        applied = program.id in applicationStatusByProgramId,
                        applicationStatus = applicationStatusByProgramId[program.id],
                    )
                }

        return StudentDashboardResDto(openJobs, myApplications, passed, recommendedJobs, upcomingPrograms)
    }

    companion object {
        private const val RECOMMENDED_JOB_LIMIT = 3
        private const val UPCOMING_PROGRAM_LIMIT = 3
    }
}
