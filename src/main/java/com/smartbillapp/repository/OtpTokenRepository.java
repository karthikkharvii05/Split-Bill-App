package com.smartbillapp.repository;

import com.smartbillapp.model.OtpToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface OtpTokenRepository extends JpaRepository<OtpToken, Long> {

    Optional<OtpToken> findTopByEmailAndTokenTypeAndVerifiedFalseOrderByCreatedAtDesc(
            String email, OtpToken.TokenType tokenType);

    void deleteByEmail(String email);
}
