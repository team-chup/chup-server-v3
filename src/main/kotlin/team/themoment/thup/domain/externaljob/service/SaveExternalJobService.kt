package team.themoment.thup.domain.externaljob.service

import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.thup.domain.application.repository.ApplicationRepository
import team.themoment.thup.domain.company.repository.CompanyRepository
import team.themoment.thup.domain.externaljob.client.ExternalJob
import team.themoment.thup.domain.job.entity.JobPositionJpaEntity
import team.themoment.thup.domain.job.entity.JobPostingJpaEntity
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform
import team.themoment.thup.domain.job.entity.constant.JobPostingSource
import team.themoment.thup.domain.job.entity.constant.JobPostingStatus
import team.themoment.thup.domain.job.repository.JobPositionRepository
import team.themoment.thup.domain.job.repository.JobPostingRepository
import team.themoment.thup.domain.user.repository.UserRepository
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime

/** 수집한 공고를 한 건씩 저장한다. 한 건이 실패해도 나머지가 저장되도록 공고마다 트랜잭션을 나눈다. */
@Service
class SaveExternalJobService(
    private val jobPostingRepository: JobPostingRepository,
    private val jobPositionRepository: JobPositionRepository,
    private val applicationRepository: ApplicationRepository,
    private val companyRepository: CompanyRepository,
    private val userRepository: UserRepository,
    private val clock: Clock,
) {
    /**
     * 같은 플랫폼·공고 ID가 있으면 갱신하고, 없으면 [registrable]일 때만 새로 등록한다.
     * [companyId]는 이름으로 찾은 기업이며, 이미 기업이 연결된 공고에는 적용하지 않는다.
     */
    @Transactional
    fun save(
        platform: ExternalPlatform,
        job: ExternalJob,
        requesterId: Long,
        companyId: Long?,
        registrable: Boolean,
    ): Result {
        val today = LocalDate.now(clock)
        val existing = jobPostingRepository.findBySourcePlatformAndExternalId(platform, job.externalId)
        val closed = !job.active || job.recruitEnd.isBefore(today)

        if (existing == null) {
            val employmentType = job.employmentType
            if (!registrable || closed || employmentType == null) {
                return Result.SKIPPED
            }
            val created =
                JobPostingJpaEntity(
                    createdBy = requireNotNull(userRepository.findByIdOrNull(requesterId)) { "등록자를 찾을 수 없습니다." },
                    companyName = job.companyName,
                    description = job.description,
                    employmentType = employmentType,
                    recruitStart = job.recruitStart,
                    recruitEnd = job.recruitEnd,
                    source = JobPostingSource.EXTERNAL,
                    sourcePlatform = platform,
                    externalUrl = job.url,
                    collectedAt = today,
                    externalId = job.externalId,
                    title = job.title,
                )
            linkCompany(created, companyId)
            created.markChecked(LocalDateTime.now(clock))
            val saved = jobPostingRepository.save(created)
            job.positionNames.forEach { jobPositionRepository.save(JobPositionJpaEntity(jobPosting = saved, name = it)) }
            return Result.CREATED
        }

        existing.refresh(
            title = job.title,
            externalUrl = job.url,
            description = job.description,
            employmentType = job.employmentType ?: existing.employmentType,
            recruitStart = job.recruitStart,
            recruitEnd = job.recruitEnd,
            today = today,
        )
        if (existing.company == null) {
            existing.companyName = job.companyName
            linkCompany(existing, companyId)
        }
        existing.markChecked(LocalDateTime.now(clock))
        updatePositions(existing, job.positionNames)
        if (closed && existing.status == JobPostingStatus.RECRUITING) {
            existing.updateStatus(JobPostingStatus.CLOSED)
            return Result.CLOSED
        }
        return Result.UPDATED
    }

    /** 원문이 내려간 공고를 마감한다. */
    @Transactional
    fun close(
        platform: ExternalPlatform,
        externalId: String,
    ) {
        val jobPosting = jobPostingRepository.findBySourcePlatformAndExternalId(platform, externalId) ?: return
        jobPosting.updateStatus(JobPostingStatus.CLOSED)
        jobPosting.markChecked(LocalDateTime.now(clock))
    }

    private fun linkCompany(
        jobPosting: JobPostingJpaEntity,
        companyId: Long?,
    ) {
        companyId?.let(companyRepository::findByIdOrNull)?.let(jobPosting::linkCompany)
    }

    private fun updatePositions(
        jobPosting: JobPostingJpaEntity,
        names: List<String>,
    ) {
        val existing = jobPositionRepository.findAllByJobPostingId(jobPosting.id!!)
        existing
            .filter { it.name !in names }
            // 관리자가 지원자를 직접 등록한 포지션은 지원 내역이 참조하므로 남긴다
            .filterNot { applicationRepository.existsByJobPositionId(it.id!!) }
            .forEach(jobPositionRepository::delete)
        val existingNames = existing.map { it.name }.toSet()
        names
            .filter { it !in existingNames }
            .forEach { jobPositionRepository.save(JobPositionJpaEntity(jobPosting = jobPosting, name = it)) }
    }

    enum class Result {
        CREATED,
        UPDATED,
        CLOSED,
        SKIPPED,
    }
}
