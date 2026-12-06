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
import team.themoment.thup.domain.job.entity.constant.CompanyType
import team.themoment.thup.domain.job.entity.constant.EmploymentType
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

    fun updateStatus(status: JobPostingStatus) {
        this.status = status
    }
}
