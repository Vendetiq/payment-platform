package com.acme.pay.repository;

import com.acme.pay.entity.FraudDecisionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface FraudDecisionRepository extends JpaRepository<FraudDecisionEntity, UUID> {
}
