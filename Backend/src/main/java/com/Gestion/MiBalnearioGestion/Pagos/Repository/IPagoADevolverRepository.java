package com.Gestion.MiBalnearioGestion.Pagos.Repository;

import com.Gestion.MiBalnearioGestion.Pagos.Entity.PagoADevolverEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface IPagoADevolverRepository extends JpaRepository<PagoADevolverEntity, Long> {
    boolean existsByPaymentIdMp(String paymentIdMp);
}
