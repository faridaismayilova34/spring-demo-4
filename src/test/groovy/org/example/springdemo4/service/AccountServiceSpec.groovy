package org.example.springdemo4.service

import org.example.springdemo4.dto.response.AccountResponse
import org.example.springdemo4.entity.AccountEntity
import org.example.springdemo4.exception.InsufficientBalanceException
import org.example.springdemo4.exception.NotFoundException
import org.example.springdemo4.mapper.AccountMapper
import org.example.springdemo4.repository.AccountRepository
import spock.lang.Specification
import spock.lang.Subject

class AccountServiceSpec extends Specification {

    AccountRepository accountRepository = Mock()
    AccountMapper accountMapper = Mock()

    @Subject
    AccountService accountService = new AccountService(accountRepository, accountMapper)

    def account(BigDecimal balance) {
        AccountEntity.builder().id(1L).ownerName('Ali').balance(balance).build()
    }

    def "debit: subtracts the amount when the balance is sufficient"() {
        given:
        def acc = account(new BigDecimal('100.00'))
        accountRepository.findById(1L) >> Optional.of(acc)

        when:
        accountService.debit(1L, new BigDecimal('30.00'))

        then:
        acc.balance == new BigDecimal('70.00')
        1 * accountRepository.save(acc)
    }

    def "debit: balance becomes zero when the amount equals the balance"() {
        given:
        def acc = account(new BigDecimal('50.00'))
        accountRepository.findById(1L) >> Optional.of(acc)

        when:
        accountService.debit(1L, new BigDecimal('50.00'))

        then:
        acc.balance == BigDecimal.ZERO
        1 * accountRepository.save(acc)
    }

    def "debit: throws InsufficientBalanceException and does not save when the balance is too low"() {
        given:
        accountRepository.findById(1L) >> Optional.of(account(new BigDecimal('10.00')))

        when:
        accountService.debit(1L, new BigDecimal('30.00'))

        then:
        def e = thrown(InsufficientBalanceException)
        e.message == 'Insufficient balance'
        0 * accountRepository.save(_)
    }

    def "debit: throws NotFoundException when the account does not exist"() {
        given:
        accountRepository.findById(99L) >> Optional.empty()

        when:
        accountService.debit(99L, BigDecimal.TEN)

        then:
        def e = thrown(NotFoundException)
        e.message == 'Account not found: 99'
        0 * accountRepository.save(_)
    }

    def "credit: adds the amount to the account balance"() {
        given:
        def acc = account(new BigDecimal('100.00'))
        accountRepository.findById(1L) >> Optional.of(acc)

        when:
        accountService.credit(1L, new BigDecimal('25.50'))

        then:
        acc.balance == new BigDecimal('125.50')
        1 * accountRepository.save(acc)
    }

    def "credit: throws NotFoundException when the account does not exist"() {
        given:
        accountRepository.findById(99L) >> Optional.empty()

        when:
        accountService.credit(99L, BigDecimal.TEN)

        then:
        thrown(NotFoundException)
        0 * accountRepository.save(_)
    }

    def "getAccount: returns the mapped response when the account exists"() {
        given:
        def acc = account(new BigDecimal('100.00'))
        def response = new AccountResponse(1L, 'Ali', new BigDecimal('100.00'))
        accountRepository.findById(1L) >> Optional.of(acc)
        accountMapper.toResponse(acc) >> response

        expect:
        accountService.getAccount(1L) == response
    }

    def "getAccount: throws NotFoundException when the account does not exist"() {
        given:
        accountRepository.findById(5L) >> Optional.empty()

        when:
        accountService.getAccount(5L)

        then:
        def e = thrown(NotFoundException)
        e.message == 'Account not found: 5'
    }
}
