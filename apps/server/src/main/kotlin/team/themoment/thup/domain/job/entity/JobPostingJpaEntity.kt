package team.themoment.thup.domain.job.entity

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import org.hibernate.annotations.CreationTimestamp
import team.themoment.thup.domain.company.entity.CompanyJpaEntity
import team.themoment.thup.domain.company.entity.constant.CompanyType
import team.themoment.thup.domain.job.entity.constant.EmploymentType
import team.themoment.thup.domain.job.entity.constant.ExternalPlatform
import team.themoment.thup.domain.job.entity.constant.JobPostingSource
import team.themoment.thup.domain.job.entity.constant.JobPostingStatus
import team.themoment.thup.domain.user.entity.UserJpaEntity
import java.time.LocalDate
import java.time.LocalDateTime

@Entity
@Table(name = "tb_job_posting")
class JobPostingJpaEntity(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_id", nullable = false)
    var createdBy: UserJpaEntity,
    @Column(name = "company_name", nullable = false, length = 100)
    var companyName: String,
    // 공고 카드 배지와 목록 필터에 쓰는 기업 유형. 기존 공고는 DB 기본값으로 GENERAL이 채워진다
    @Enumerated(EnumType.STRING)
    @Column(
        name = "company_type",
        nullable = false,
        columnDefinition = "VARCHAR(30) NOT NULL DEFAULT 'GENERAL'",
    )
    var companyType: CompanyType = CompanyType.GENERAL,
    @Column(name = "description", nullable = false, length = 2000)
    var description: String,
    @Enumerated(EnumType.STRING)
    @Column(name = "employment_type", nullable = false)
    var employmentType: EmploymentType,
    @Column(name = "recruit_start", nullable = false)
    var recruitStart: LocalDate,
    @Column(name = "recruit_end", nullable = false)
    var recruitEnd: LocalDate,
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    var status: JobPostingStatus = JobPostingStatus.RECRUITING,
    // 교내/외부 공고 구분. 기존 공고는 DB 기본값으로 INTERNAL이 채워진다
    @Enumerated(EnumType.STRING)
    @Column(
        name = "source",
        nullable = false,
        columnDefinition = "VARCHAR(20) NOT NULL DEFAULT 'INTERNAL'",
    )
    var source: JobPostingSource = JobPostingSource.INTERNAL,
    // 외부 공고일 때만 값이 있다
    @Enumerated(EnumType.STRING)
    @Column(name = "source_platform", length = 20)
    var sourcePlatform: ExternalPlatform? = null,
    @Column(name = "external_url", length = 500)
    var externalUrl: String? = null,
    // 외부 공고를 수집(등록)한 날짜. 교내 공고는 null이다
    @Column(name = "collected_at")
    var collectedAt: LocalDate? = null,
    // 기업 정보 도입 전에 등록했거나 기업을 선택하지 않은 공고는 null이다
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "company_id")
    var company: CompanyJpaEntity? = null,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    var id: Long? = null
        protected set

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    var createdAt: LocalDateTime? = null
        protected set

    fun update(
        companyName: String,
        companyType: CompanyType,
        description: String,
        employmentType: EmploymentType,
        recruitStart: LocalDate,
        recruitEnd: LocalDate,
    ) {
        this.companyName = companyName
        this.companyType = companyType
        this.description = description
        this.employmentType = employmentType
        this.recruitStart = recruitStart
        this.recruitEnd = recruitEnd
    }

    fun updateSource(
        source: JobPostingSource,
        sourcePlatform: ExternalPlatform?,
        externalUrl: String?,
        today: LocalDate,
    ) {
        this.source = source
        this.sourcePlatform = sourcePlatform
        this.externalUrl = externalUrl
        // 이미 수집한 외부 공고는 링크를 고쳐도 최초 수집일을 유지한다
        collectedAt = if (isExternal) collectedAt ?: today else null
    }

    /** 기업을 연결하고, 목록 검색·필터에 쓰는 기업명과 유형을 기업 정보에 맞춘다. */
    fun linkCompany(company: CompanyJpaEntity) {
        this.company = company
        companyName = company.name
        companyType = company.type
    }

    val isExternal: Boolean
        get() = source == JobPostingSource.EXTERNAL

    fun updateStatus(status: JobPostingStatus) {
        this.status = status
    }
}
