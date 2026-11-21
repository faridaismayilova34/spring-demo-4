package org.example.springdemo4.service

import io.jsonwebtoken.MalformedJwtException
import jakarta.servlet.FilterChain
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.security.core.userdetails.User
import spock.lang.Specification
import spock.lang.Subject

class JwtAuthFilterSpec extends Specification {

    JwtService jwtService = Mock()
    MyUserDetailsService userDetailsService = Mock()
    FilterChain chain = Mock()

    @Subject
    JwtAuthFilter filter = new JwtAuthFilter(jwtService, userDetailsService)

    def request = new MockHttpServletRequest()
    def response = new MockHttpServletResponse()
    def userDetails = new User('ali', 'x', [new SimpleGrantedAuthority('ROLE_ADMIN')])

    def setup() { SecurityContextHolder.clearContext() }
    def cleanup() { SecurityContextHolder.clearContext() }

    def "does not authenticate and continues the chain when there is no Authorization header"() {
        when:
        filter.doFilter(request, response, chain)

        then:
        1 * chain.doFilter(request, response)
        0 * jwtService._
        SecurityContextHolder.context.authentication == null
    }

    def "ignores a non-Bearer Authorization header (e.g. Basic)"() {
        given:
        request.addHeader('Authorization', 'Basic YWxpOnB3')

        when:
        filter.doFilter(request, response, chain)

        then:
        1 * chain.doFilter(request, response)
        0 * jwtService._
        SecurityContextHolder.context.authentication == null
    }

    def "sets the authentication in the SecurityContext for a valid access token"() {
        given:
        request.addHeader('Authorization', 'Bearer GOOD')
        jwtService.extractUsername('GOOD') >> 'ali'
        userDetailsService.loadUserByUsername('ali') >> userDetails
        jwtService.isAccessTokenValid('GOOD', userDetails) >> true

        when:
        filter.doFilter(request, response, chain)

        then:
        1 * chain.doFilter(request, response)
        def auth = SecurityContextHolder.context.authentication
        auth.principal == userDetails
        auth.authorities*.authority == ['ROLE_ADMIN']
    }

    def "does not authenticate and continues the chain when the token cannot be parsed"() {
        given:
        request.addHeader('Authorization', 'Bearer BAD')
        jwtService.extractUsername('BAD') >> { throw new MalformedJwtException('bad') }

        when:
        filter.doFilter(request, response, chain)

        then:
        1 * chain.doFilter(request, response)
        0 * userDetailsService.loadUserByUsername(_)
        SecurityContextHolder.context.authentication == null
    }

    def "does not authenticate when the token is not an access token (e.g. a refresh token)"() {
        given:
        request.addHeader('Authorization', 'Bearer REFRESH')
        jwtService.extractUsername('REFRESH') >> 'ali'
        userDetailsService.loadUserByUsername('ali') >> userDetails
        jwtService.isAccessTokenValid('REFRESH', userDetails) >> false

        when:
        filter.doFilter(request, response, chain)

        then:
        1 * chain.doFilter(request, response)
        SecurityContextHolder.context.authentication == null
    }

    def "does not reload user when SecurityContext already has an authentication"() {
        given:
        def existingAuth = new UsernamePasswordAuthenticationToken(
                userDetails, null, userDetails.authorities
        )
        SecurityContextHolder.context.authentication = existingAuth
        request.addHeader('Authorization', 'Bearer GOOD')
        jwtService.extractUsername('GOOD') >> 'ali'

        when:
        filter.doFilter(request, response, chain)

        then:
        1 * chain.doFilter(request, response)
        0 * userDetailsService.loadUserByUsername(_)
        0 * jwtService.isAccessTokenValid(_, _)
        SecurityContextHolder.context.authentication == existingAuth
    }
}