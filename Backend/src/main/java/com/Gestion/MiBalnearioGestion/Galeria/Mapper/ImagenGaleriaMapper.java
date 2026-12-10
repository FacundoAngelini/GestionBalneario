package com.Gestion.MiBalnearioGestion.Galeria.Mapper;

import com.Gestion.MiBalnearioGestion.Common.Configuracion.IMapper;
import com.Gestion.MiBalnearioGestion.Galeria.DTO.ImagenGaleriaDTO;
import com.Gestion.MiBalnearioGestion.Galeria.Entity.ImagenGaleriaEntity;
import lombok.RequiredArgsConstructor;
import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ImagenGaleriaMapper implements IMapper<ImagenGaleriaEntity, ImagenGaleriaDTO> {

    private final ModelMapper modelMapper;

    @Override
    public ImagenGaleriaDTO convertToDTO(ImagenGaleriaEntity entidad) {
        return modelMapper.map(entidad, ImagenGaleriaDTO.class);
    }

    @Override
    public ImagenGaleriaEntity convertToEntity(ImagenGaleriaDTO dto, Class<ImagenGaleriaEntity> entityClass) {
        return modelMapper.map(dto, entityClass);
    }
}
