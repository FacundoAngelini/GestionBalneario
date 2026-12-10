package com.Gestion.MiBalnearioGestion.Mapa.Repository;

import com.Gestion.MiBalnearioGestion.Mapa.Entity.MapaBalnearioEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface MapaBalnearioRepository extends JpaRepository<MapaBalnearioEntity, Long> {
}
