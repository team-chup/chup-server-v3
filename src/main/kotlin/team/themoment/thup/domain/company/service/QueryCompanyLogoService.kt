package team.themoment.thup.domain.company.service

import org.springframework.core.io.Resource
import org.springframework.data.repository.findByIdOrNull
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import team.themoment.sdk.exception.ExpectedException
import team.themoment.thup.domain.company.repository.CompanyRepository
import team.themoment.thup.global.storage.FileStorageService

@Service
class QueryCompanyLogoService(
    private val companyRepository: CompanyRepository,
    private val fileStorageService: FileStorageService,
) {
    data class Logo(
        val resource: Resource,
        val mediaType: MediaType,
    )

    @Transactional(readOnly = true)
    fun execute(companyId: Long): Logo {
        val company =
            companyRepository.findByIdOrNull(companyId)
                ?: throw ExpectedException("기업을 찾을 수 없습니다.", HttpStatus.NOT_FOUND)
        val logoKey = company.logoKey
        val logoContentType = company.logoContentType
        if (logoKey == null || logoContentType == null) {
            throw ExpectedException("등록된 로고가 없습니다.", HttpStatus.NOT_FOUND)
        }
        return Logo(fileStorageService.loadAsResource(logoKey), MediaType.parseMediaType(logoContentType))
    }
}
