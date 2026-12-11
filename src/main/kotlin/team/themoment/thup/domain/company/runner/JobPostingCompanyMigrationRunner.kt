package team.themoment.thup.domain.company.runner

import org.slf4j.LoggerFactory
import org.springframework.boot.context.event.ApplicationReadyEvent
import org.springframework.context.event.EventListener
import org.springframework.stereotype.Component
import team.themoment.thup.domain.company.service.MigrateJobPostingCompaniesService

/**
 * 기업명만 입력해 등록한 공고를 기동 직후 기업 데이터로 옮긴다.
 *
 * 별도의 DB 마이그레이션 도구가 없어 애플리케이션에서 처리한다.
 * 실패해도 공고 조회에는 영향이 없으므로 기동을 막지 않고, 다음 기동 때 다시 시도한다.
 */
@Component
class JobPostingCompanyMigrationRunner(
    private val migrateJobPostingCompaniesService: MigrateJobPostingCompaniesService,
) {
    @EventListener(ApplicationReadyEvent::class)
    fun migrateOnStartup() {
        try {
            val result = migrateJobPostingCompaniesService.execute()
            if (result.linkedPostingCount > 0) {
                log.info(
                    "Migrated job posting companies. linkedPostings={}, createdCompanies={}",
                    result.linkedPostingCount,
                    result.createdCompanyNames.joinToString(", "),
                )
            }
        } catch (e: Exception) {
            log.error("Failed to migrate job posting companies.", e)
        }
    }

    companion object {
        private val log = LoggerFactory.getLogger(JobPostingCompanyMigrationRunner::class.java)
    }
}
