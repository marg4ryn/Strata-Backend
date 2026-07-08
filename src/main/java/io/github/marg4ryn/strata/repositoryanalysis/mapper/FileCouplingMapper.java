package io.github.marg4ryn.strata.repositoryanalysis.mapper;

import org.springframework.stereotype.Component;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.coupling.model.CoupledFile;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.coupling.model.FileCoupling;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.coupling.repository.FileCouplingRepository.*;
import io.github.marg4ryn.strata.repositoryanalysis.dto.FileCouplingDTO;

import java.util.List;

@Component
public class FileCouplingMapper {

    public FileCouplingDTO toDTO(FileCoupling fileCoupling) {
        if (fileCoupling == null) return null;

        List<FileCouplingDTO.CoupledFileDTO> coupledFilesDTOs = fileCoupling.getCoupledFiles().stream()
                .map(this::toCoupledFileDTO)
                .toList();

        return new FileCouplingDTO(
                fileCoupling.getFilePath(),
                coupledFilesDTOs
        );
    }

    public FileCouplingDTO toDTO(FileCouplingDataProjection projection) {
        if (projection == null) return null;

        List<FileCouplingDTO.CoupledFileDTO> coupledFilesDTOs = projection.getCoupledFiles().stream()
                .map(this::toCoupledFileDTO)
                .toList();

        return new FileCouplingDTO(
                projection.getFilePath(),
                coupledFilesDTOs
        );
    }

    private FileCouplingDTO.CoupledFileDTO toCoupledFileDTO(CoupledFile coupledFile) {
        return new FileCouplingDTO.CoupledFileDTO(
                coupledFile.getFilePath(),
                coupledFile.getSharedCommits(),
                coupledFile.getCouplingPercentage()
        );
    }

}
