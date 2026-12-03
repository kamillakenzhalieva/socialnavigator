package com.social_navigator_ar.demo.repository;

import com.social_navigator_ar.demo.model.Marker; // Используйте вашу сущность Marker
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository // Опционально, JpaRepository уже является Spring бином
public interface MarkerRepository extends JpaRepository<Marker, Long> {
    // Только опубликованные маркеры — для отображения на публичной карте
    List<Marker> findByPublishedTrue();

    // Свободные точки: опубликованы и ещё не привязаны ни к одному профилю поставщика
    @Query("select m from Marker m where m.published = true and m.id not in " +
            "(select p.marker.id from ProviderProfile p where p.marker is not null)")
    List<Marker> findFreeMarkers();
}

