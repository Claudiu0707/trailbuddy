package ro.trailbuddy.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.trailbuddy.config.ApiException;
import ro.trailbuddy.dto.TrailDtos.*;
import ro.trailbuddy.entity.Region;
import ro.trailbuddy.repository.RegionRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional
public class RegionService {
    private final RegionRepository regions;

    @Transactional(readOnly = true)
    public List<RegionDto> list() {
        return regions.findAllByOrderByName().stream().map(RegionService::dto).toList();
    }

    public RegionDto create(RegionRequest request) {
        if (regions.existsByNameIgnoreCase(request.name().trim())) {
            throw ApiException.conflict("REGION_EXISTS", "A region with this name already exists");
        }
        Region region = new Region();
        region.setName(request.name().trim());
        region.setDescription(request.description());
        region.setBoundary(Geo.polygon(request.boundary()));
        region.setForecastElevationM(request.forecastElevationM());
        return dto(regions.save(region));
    }

    Region get(Long id) {
        return regions.findById(id).orElseThrow(() -> ApiException.notFound("Region"));
    }

    private static RegionDto dto(Region r) {
        return new RegionDto(r.getId(), r.getName(), r.getDescription(),
                Geo.latLngs(r.getBoundary().getExteriorRing().getCoordinates()));
    }
}
