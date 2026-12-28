package team.themoment.thup.domain.company.service

import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.company.repository.CompanyRepository
import team.themoment.thup.domain.job.repository.JobPostingRepository
import team.themoment.thup.global.storage.FileStorageService
import team.themoment.thup.global.storage.deleteAfterCommit

@Service
class DeleteCompanyService(
    private val companyRepository: CompanyRepository,
    private val jobPostingRepository: JobPostingRepository,
    private val fileStorageService: FileStorageService,
) {
    @Transactional
    fun execute(companyId: Long) {
        // 공고를 확인하는 동안 새 공고가 연결되지 않도록 기업 행을 먼저 잠근다
        val company =
            companyRepository.findByIdForUpdate(companyId)
                ?: throw ExpectedException("기업을 찾을 수 없습니다.", HttpStatus.NOT_FOUND)
        if (jobPostingRepository.existsByCompanyId(companyId)) {
            throw ExpectedException("공고가 연결된 기업은 삭제할 수 없습니다.", HttpStatus.CONFLICT)
        }

        companyRepository.delete(company)
        company.logoKey?.let(fileStorageService::deleteAfterCommit)
    }
}
