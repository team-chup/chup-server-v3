package team.themoment.thup.domain.company.service

import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.company.dto.CompanyResponse
import team.themoment.thup.domain.company.repository.CompanyRepository
import team.themoment.thup.global.storage.FileStorageService
import team.themoment.thup.global.storage.deleteAfterCommit

@Service
class DeleteCompanyLogoService(
    private val companyRepository: CompanyRepository,
    private val fileStorageService: FileStorageService,
) {
    @Transactional
    fun execute(companyId: Long): CompanyResponse {
        val company =
            companyRepository.findByIdForUpdate(companyId)
                ?: throw ExpectedException("기업을 찾을 수 없습니다.", HttpStatus.NOT_FOUND)

        val previousKey = company.logoKey
        company.removeLogo()
        previousKey?.let(fileStorageService::deleteAfterCommit)

        return CompanyResponse.from(company)
    }
}
