package team.themoment.thup.domain.company.runner

import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import org.springframework.boot.test.context.runner.ApplicationContextRunner
import team.themoment.thup.domain.company.service.MigrateJobPostingCompaniesService
import java.util.function.Supplier

class JobPostingCompanyMigrationRunnerTest :
    DescribeSpec({
        val contextRunner =
            ApplicationContextRunner()
                .withBean(
                    MigrateJobPostingCompaniesService::class.java,
                    Supplier { mockk<MigrateJobPostingCompaniesService>() },
                ).withUserConfiguration(JobPostingCompanyMigrationRunner::class.java)

        fun isRegistered(vararg properties: String): Boolean {
            var registered = false
            contextRunner.withPropertyValues(*properties).run { context ->
                registered = context.getBeansOfType(JobPostingCompanyMigrationRunner::class.java).isNotEmpty()
            }
            return registered
        }

        it("설정을 켠 환경에서만 이전을 실행한다") {
            isRegistered("job-posting-company-migration.enabled=true") shouldBe true
            isRegistered("job-posting-company-migration.enabled=false") shouldBe false
            isRegistered() shouldBe false
        }
    })
