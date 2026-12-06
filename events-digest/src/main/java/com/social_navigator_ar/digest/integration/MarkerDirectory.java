package com.social_navigator_ar.digest.integration;

import java.util.List;
import java.util.Optional;

/**
 * Порт доступа к точкам на карте основного сервиса.
 * Позже адаптер может быть заменён на REST-вызовы без правок бизнес-логики дайджеста.
 */
public interface MarkerDirectory {

    Optional<MarkerInfo> findById(Long id);

    /** Опубликованные точки для выбора площадки, с необязательным поиском по названию/адресу. */
    List<MarkerInfo> findPublished(String query, int limit);
}
