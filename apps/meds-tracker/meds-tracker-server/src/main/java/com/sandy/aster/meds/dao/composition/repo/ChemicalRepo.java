package com.sandy.aster.meds.dao.composition.repo;

import com.sandy.aster.meds.dao.composition.Chemical;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChemicalRepo extends JpaRepository<Chemical, Long> {
}
