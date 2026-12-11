package team.themoment.thup.domain.job.service

import org.springframework.data.repository.findByIdOrNull
import org.springframework.http.HttpStatus
import org.springframework.security.oauth2.core.user.OAuth2User
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.multipart.MultipartFile
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.company.entity.constant.CompanyType
import team.themoment.thup.domain.company.repository.CompanyRepository
import team.themoment.thup.domain.job.discord.JobPostingDiscordNotifier
import team.themoment.thup.domain.job.discord.JobPostingNotification
import team.themoment.thup.domain.job.dto.JobPostingDetailResponse
import team.themoment.thup.domain.job.entity.AttachmentJpaEntity
import team.themoment.thup.domain.job.entity.JobPositionJpaEntity
import team.themoment.thup.domain.job.entity.JobPostingJpaEntity
import team.themoment.thup.domain.job.entity.constant.EmploymentType
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform
import team.themoment.thup.domain.job.entity.constant.JobPostingSource
import team.themoment.thup.domain.job.repository.AttachmentRepository
import team.themoment.thup.domain.job.repository.JobPositionRepository
import team.themoment.thup.domain.job.repository.JobPostingRepository
import team.themoment.thup.domain.job.util.AttachmentFileTypeResolver
import team.themoment.thup.domain.job.util.JobPostingSourceResolver
import team.themoment.thup.domain.user.repository.UserRepository
import team.themoment.thup.global.security.userId
import team.themoment.thup.global.storage.FileStorageService
import team.themoment.thup.global.time.AppTimeZone
import java.time.LocalDate

@Service
class CreateJobPostingService(
    private val jobPostingRepository: JobPostingRepository,
    private val jobPositionRepository: JobPositionRepository,
    private val attachmentRepository: AttachmentRepository,
    private val userRepository: UserRepository,
    private val companyRepository: CompanyRepository,
    private val fileStorageService: FileStorageService,
    private val jobPostingDiscordNotifier: JobPostingDiscordNotifier,
) {
    @Transactional
    fun execute(
        admin: OAuth2User,
        companyName: String?,
        companyType: CompanyType?,
        description: String,
        employmentType: EmploymentType,
        recruitStart: LocalDate,
        recruitEnd: LocalDate,
        positionNames: List<String>,
        attachments: List<MultipartFile>?,
        source: JobPostingSource?,
        sourcePlatform: ExternalPlatform?,
        externalUrl: String?,
        companyId: Long?,
    ): JobPostingDetailResponse {
        val resolvedSource =
            JobPostingSourceResolver.resolve(source ?: JobPostingSource.INTERNAL, sourcePlatform, externalUrl)
        validateAttachments(attachments)
        // 기업을 등록할 때 같은 이름의 공고를 찾아 연결하므로 기업명과 같이 앞뒤 공백을 지운다
        val trimmedCompanyName = companyName?.trim().orEmpty()
        if (companyId == null && trimmedCompanyName.isEmpty()) {
            throw ExpectedException("기업을 선택해야 합니다.", HttpStatus.BAD_REQUEST)
        }

        val createdBy =
            userRepository.findByIdOrNull(admin.userId)
                ?: throw ExpectedException("사용자를 찾을 수 없습니다.", HttpStatus.NOT_FOUND)
        // companyId를 생략해도 이름이 같은 기업이 있으면 연결한다. 기업을 등록할 때 공고를 연결하는 규칙과 같다
        val company =
            if (companyId == null) {
                companyRepository.findByName(trimmedCompanyName)
            } else {
                companyRepository.findByIdOrNull(companyId)
                    ?: throw ExpectedException("기업을 찾을 수 없습니다.", HttpStatus.NOT_FOUND)
            }

        val jobPosting =
            JobPostingJpaEntity(
                createdBy = createdBy,
                companyName = trimmedCompanyName,
                companyType = companyType ?: CompanyType.GENERAL,
                description = description,
                employmentType = employmentType,
                recruitStart = recruitStart,
                recruitEnd = recruitEnd,
            )
        jobPosting.updateSource(
            resolvedSource.source,
            resolvedSource.sourcePlatform,
            resolvedSource.externalUrl,
            LocalDate.now(AppTimeZone.KST),
        )
        company?.let(jobPosting::linkCompany)
        val saved = jobPostingRepository.save(jobPosting)

        val savedPositions =
            positionNames.map { name ->
                jobPositionRepository.save(JobPositionJpaEntity(jobPosting = saved, name = name))
            }

        val savedAttachments = saveAttachments(saved, attachments)

        jobPostingDiscordNotifier.notifyCreated(
            JobPostingNotification(
                companyName = saved.companyName,
                description = saved.description,
                employmentType = saved.employmentType,
                positionNames = savedPositions.map { it.name },
                recruitStart = saved.recruitStart,
                recruitEnd = saved.recruitEnd,
                createdByName = createdBy.name,
            ),
        )

        return JobPostingDetailResponse.of(saved, savedPositions, savedAttachments)
    }

    private fun validateAttachments(attachments: List<MultipartFile>?) {
        if (attachments.isNullOrEmpty()) {
            return
        }
        if (attachments.size > MAX_ATTACHMENTS) {
            throw ExpectedException("첨부파일은 최대 ${MAX_ATTACHMENTS}개까지 등록할 수 있습니다.", HttpStatus.PAYLOAD_TOO_LARGE)
        }
        for (file in attachments) {
            if (file.size > MAX_ATTACHMENT_SIZE_BYTES) {
                throw ExpectedException("첨부파일 용량이 너무 큽니다.", HttpStatus.PAYLOAD_TOO_LARGE)
            }
        }
    }

    private fun saveAttachments(
        jobPosting: JobPostingJpaEntity,
        attachments: List<MultipartFile>?,
    ): List<AttachmentJpaEntity> {
        if (attachments == null) {
            return emptyList()
        }
        return attachments.map { file ->
            val fileType = AttachmentFileTypeResolver.resolve(file)
            val stored = fileStorageService.store(file, "job-attachments/${jobPosting.id}")

            attachmentRepository.save(
                AttachmentJpaEntity(
                    jobPosting = jobPosting,
                    fileName = stored.originalFileName,
                    fileUrl = stored.storageKey,
                    fileType = fileType,
                    fileSize = stored.size.toInt(),
                ),
            )
        }
    }

    companion object {
        private const val MAX_ATTACHMENTS = 5
        private const val MAX_ATTACHMENT_SIZE_BYTES = 20L * 1024 * 1024
    }
}
