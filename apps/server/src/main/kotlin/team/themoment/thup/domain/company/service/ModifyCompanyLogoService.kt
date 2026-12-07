package team.themoment.thup.domain.company.service

import org.springframework.data.repository.findByIdOrNull
import org.springframework.http.HttpStatus
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.multipart.MultipartFile
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.company.dto.CompanyResponse
import team.themoment.thup.domain.company.repository.CompanyRepository
import team.themoment.thup.domain.company.util.LogoContentTypeResolver
import team.themoment.thup.global.storage.FileStorageService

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
            companyRepository.findByIdOrNull(companyId)
                ?: throw ExpectedException("기업을 찾을 수 없습니다.", HttpStatus.NOT_FOUND)

        val previousKey = company.logoKey
        val stored = fileStorageService.store(file, "company-logos/$companyId")
        company.changeLogo(stored.storageKey, contentType)
        // DB 반영에 실패했는데 기존 파일만 지워지지 않도록 먼저 반영한다
        companyRepository.flush()
        previousKey?.let(fileStorageService::delete)

        return CompanyResponse.from(company)
    }

    companion object {
        private const val MAX_LOGO_SIZE_BYTES = 5L * 1024 * 1024
    }
}
