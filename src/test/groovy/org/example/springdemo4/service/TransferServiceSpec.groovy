package org.example.springdemo4.service

import org.example.springdemo4.dto.request.TransferRequest
import org.example.springdemo4.exception.InsufficientBalanceException
import org.example.springdemo4.exception.NotFoundException
import spock.lang.Specification
import spock.lang.Subject

class TransferServiceSpec extends Specification {

    AccountService accountService = Mock()
    AuditLogService auditLogService = Mock()

    @Subject
    TransferService transferService = new TransferService(accountService, auditLogService)

    def request = new TransferRequest(1L, 2L, new BigDecimal('50.00'))

    def "transfer: writes the audit log first, then debits, then credits"() {
        when:
        def result = transferService.transfer(request)

        then:
        1 * auditLogService.saveLog('Transfer attempted')

        then:
        1 * accountService.debit(1L, request.amount)

        then:
        1 * accountService.credit(2L, request.amount)
        result == 'Transfer completed successfully.'
    }

    def "transfer: does not credit when the debit fails"() {
        given:
        accountService.debit(1L, request.amount) >> { throw new InsufficientBalanceException('Insufficient balance') }

        when:
        transferService.transfer(request)

        then:
        thrown(InsufficientBalanceException)
        1 * auditLogService.saveLog('Transfer attempted')
        0 * accountService.credit(*_)
    }

    def "transfer: throws NotFoundException when the sender account does not exist"() {
        given:
        accountService.debit(1L, _ as BigDecimal) >> { throw new NotFoundException('Account not found: 1') }

        when:
        transferService.transfer(request)

        then:
        thrown(NotFoundException)
        0 * accountService.credit(*_)
    }

    def "transfer: propagates the exception when the receiver account does not exist"() {
        given:
        accountService.credit(2L, _ as BigDecimal) >> { throw new NotFoundException('Account not found: 2') }

        when:
        transferService.transfer(request)

        then:
        def e = thrown(NotFoundException)
        e.message == 'Account not found: 2'
    }

    def "transferWithFailure: debits and credits, then throws a RuntimeException"() {
        when:
        transferService.transferWithFailure(request)

        then:
        def e = thrown(RuntimeException)
        e.message == 'Transfer failed for testing'
        1 * auditLogService.saveLog('Transfer attempted')
        1 * accountService.debit(1L, request.amount)
        1 * accountService.credit(2L, request.amount)
    }

    def "testMandatory: only debits, without credit or audit log"() {
        when:
        def result = transferService.testMandatory(request)

        then:
        1 * accountService.debit(1L, request.amount)
        0 * accountService.credit(*_)
        0 * auditLogService.saveLog(_)
        result == 'Mandatory test completed successfully.'
    }
}