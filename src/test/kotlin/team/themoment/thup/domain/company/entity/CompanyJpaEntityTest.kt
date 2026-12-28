package team.themoment.thup.domain.company.entity

import io.kotest.core.spec.style.DescribeSpec
import io.kotest.matchers.shouldBe
import team.themoment.thup.domain.company.entity.constant.CompanyType
import team.themoment.thup.domain.company.entity.constant.MouStatus
import team.themoment.thup.support.company
import java.time.LocalDate

class CompanyJpaEntityTest :
    DescribeSpec({
        val today = LocalDate.of(2026, 12, 28)

        describe("MOU 만료 상태") {
            it("만료일이 60일 넘게 남았으면 ACTIVE, 만료일 당일까지는 EXPIRING_SOON, 지났으면 EXPIRED다") {
                listOf(
                    61L to MouStatus.ACTIVE,
                    60L to MouStatus.EXPIRING_SOON,
                    0L to MouStatus.EXPIRING_SOON,
                    -1L to MouStatus.EXPIRED,
                ).forEach { (daysLeft, expected) ->
                    val target = company(mouStart = today.minusYears(1), mouEnd = today.plusDays(daysLeft))

                    target.mouStatusAt(today) shouldBe expected
                }
            }

            it("만료일이 없으면 null이다") {
                company(type = CompanyType.GENERAL).mouStatusAt(today) shouldBe null
                company(type = CompanyType.MOU).mouStatusAt(today) shouldBe null
            }
        }
    })
