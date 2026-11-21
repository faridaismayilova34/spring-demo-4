package org.example.springdemo4.service

import io.jsonwebtoken.ExpiredJwtException
import io.jsonwebtoken.MalformedJwtException
import org.example.springdemo4.dto.request.LoginRequest
import org.example.springdemo4.dto.request.RefreshTokenRequest
import org.example.springdemo4.dto.response.AccessTokenResponse
import org.example.springdemo4.dto.response.AuthResponse
import org.example.springdemo4.exception.InvalidTokenException
import org.springframework.security.authentication.AuthenticationManager
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.authority.SimpleGrantedAuthority
import org.springframework.security.core.userdetails.User
import org.springframework.security.core.userdetails.UsernameNotFoundException
import spock.lang.Specification
import spock.lang.Subject

class AuthServiceSpec extends Specification {

    AuthenticationManager authenticationManager = Mock()
    MyUserDetailsService userDetailsService = Mock()
    JwtService jwtService = Mock()

    @Subject
    AuthService authService = new AuthService(authenticationManager, userDetailsService, jwtService)

    def userDetails = new User('ali', 'ENCODED', [new SimpleGrantedAuthority('ROLE_USER')])

    // ---------- login ----------

    def "login: returns access and refresh tokens for valid credentials"() {
        when:
        def result = authService.login(new LoginRequest('ali', 'Passw0rd!'))

        then:
        1 * authenticationManager.authenticate({ UsernamePasswordAuthenticationToken t ->
            t.principal == 'ali' && t.credentials == 'Passw0rd!'
        })
        1 * userDetailsService.loadUserByUsername('ali') >> userDetails
        1 * jwtService.generateAccessToken(userDetails) >> 'ACCESS'
        1 * jwtService.generateRefreshToken(userDetails) >> 'REFRESH'
        result == new AuthResponse('ACCESS', 'REFRESH')
    }

    def "login: throws BadCredentialsException and generates no tokens for a wrong password"() {
        given:
        authenticationManager.authenticate(_) >> { throw new BadCredentialsException('Bad credentials') }

        when:
        authService.login(new LoginRequest('ali', 'wrong'))

        then:
        thrown(BadCredentialsException)
        0 * userDetailsService.loadUserByUsername(_)
        0 * jwtService.generateAccessToken(_)
        0 * jwtService.generateRefreshToken(_)
    }

    // ---------- refresh ----------

    def "refresh: returns a new access token for a valid refresh token"() {
        given:
        jwtService.extractUsername('REFRESH') >> 'ali'
        userDetailsService.loadUserByUsername('ali') >> userDetails
        jwtService.isRefreshTokenValid('REFRESH', userDetails) >> true
        jwtService.generateAccessToken(userDetails) >> 'NEW_ACCESS'

        expect:
        authService.refresh(new RefreshTokenRequest('REFRESH')) == new AccessTokenResponse('NEW_ACCESS')
    }

    def "refresh: throws InvalidTokenException when the token is not a refresh token (e.g. an access token was sent)"() {
        given:
        jwtService.extractUsername('ACCESS') >> 'ali'
        userDetailsService.loadUserByUsername('ali') >> userDetails
        jwtService.isRefreshTokenValid('ACCESS', userDetails) >> false

        when:
        authService.refresh(new RefreshTokenRequest('ACCESS'))

        then:
        def e = thrown(InvalidTokenException)
        e.message == 'Refresh token is invalid'
        0 * jwtService.generateAccessToken(_)
    }

    def "refresh: throws InvalidTokenException when the token cannot be parsed (#ex.class.simpleName)"() {
        given:
        jwtService.extractUsername('BAD') >> { throw ex }

        when:
        authService.refresh(new RefreshTokenRequest('BAD'))

        then:
        def e = thrown(InvalidTokenException)
        e.message == 'Refresh token is invalid or expired'

        where:
        ex << [
                new MalformedJwtException('malformed'),
                new ExpiredJwtException(null, null, 'expired'),
                new IllegalArgumentException('empty')
        ]
    }

    def "refresh: throws InvalidTokenException when the user in the token no longer exists"() {
        given:
        jwtService.extractUsername('REFRESH') >> 'ghost'
        userDetailsService.loadUserByUsername('ghost') >> { throw new UsernameNotFoundException('User not found: ghost') }

        when:
        authService.refresh(new RefreshTokenRequest('REFRESH'))

        then:
        def e = thrown(InvalidTokenException)
        e.message == 'Refresh token is invalid or expired'
    }
}