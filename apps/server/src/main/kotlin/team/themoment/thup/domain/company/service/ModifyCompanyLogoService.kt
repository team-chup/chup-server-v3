package team.themoment.thup.domain.company.service

import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.multipart.MultipartFile
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.company.dto.CompanyResponse
import team.themoment.thup.domain.company.repository.CompanyRepository
import team.themoment.thup.domain.company.util.LogoContentTypeResolver
import team.themoment.thup.global.storage.FileStorageService
import team.themoment.thup.global.storage.deleteAfterCommit
import team.themoment.thup.global.storage.deleteOnRollback

@Service
class ModifyCompanyLogoService(
    private val companyRepository: CompanyRepository,
    private val fileStorageService: FileStorageService,
) {
    @Transactional
    fun execute(
        companyId: Long,
        file: MultipartFile,
    ): CompanyResponse {
        if (file.size > MAX_LOGO_SIZE_BYTES) {
            throw ExpectedException("로고는 5MB 이하로 등록해야 합니다.", HttpStatus.PAYLOAD_TOO_LARGE)
        }
        val contentType = LogoContentTypeResolver.resolve(file)
        val company =
            companyRepository.findByIdForUpdate(companyId)
                ?: throw ExpectedException("기업을 찾을 수 없습니다.", HttpStatus.NOT_FOUND)

        val previousKey = company.logoKey
        val stored = fileStorageService.store(file, "company-logos/$companyId")
        fileStorageService.deleteOnRollback(stored.storageKey)
        company.changeLogo(stored.storageKey, contentType)
        previousKey?.let(fileStorageService::deleteAfterCommit)

        return CompanyResponse.from(company)
    }

    companion object {
        private const val MAX_LOGO_SIZE_BYTES = 5L * 1024 * 1024
    }
}
