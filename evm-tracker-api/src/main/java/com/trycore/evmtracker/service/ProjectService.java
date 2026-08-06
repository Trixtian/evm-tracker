package com.trycore.evmtracker.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trycore.evmtracker.dto.request.ProjectRequestDTO;
import com.trycore.evmtracker.dto.response.ProjectEvmResponseDTO;
import com.trycore.evmtracker.dto.response.ProjectResponseDTO;
import com.trycore.evmtracker.entity.Project;
import com.trycore.evmtracker.mapper.ProjectMapper;
import com.trycore.evmtracker.repository.ProjectRepository;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;

/** Project use cases. Read operations return entities already enriched with EVM indicators. */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ProjectService {

    private static final String PROJECT_NOT_FOUND_TEMPLATE = "Project %d was not found";

    private final ProjectRepository projectRepository;
    private final ProjectMapper projectMapper;
    private final EvmCalculationService evmCalculationService;

    @Transactional
    public ProjectResponseDTO create(ProjectRequestDTO request) {
        Project savedProject = projectRepository.save(projectMapper.toEntity(request));
        return projectMapper.toResponse(savedProject);
    }

    public List<ProjectEvmResponseDTO> findAll() {
        return projectRepository.findAllBy().stream()
                .map(evmCalculationService::calculateProjectEvm)
                .toList();
    }

    public ProjectEvmResponseDTO findById(Long projectId) {
        return evmCalculationService.calculateProjectEvm(requireProject(projectId));
    }

    @Transactional
    public ProjectResponseDTO update(Long projectId, ProjectRequestDTO request) {
        Project project = requireProject(projectId);
        projectMapper.applyRequest(project, request);
        return projectMapper.toResponse(project);
    }

    /** Cascading and orphan removal delete the project activities along with it. */
    @Transactional
    public void delete(Long projectId) {
        projectRepository.delete(requireProject(projectId));
    }

    private Project requireProject(Long projectId) {
        return projectRepository.findWithActivitiesById(projectId)
                .orElseThrow(() -> new EntityNotFoundException(PROJECT_NOT_FOUND_TEMPLATE.formatted(projectId)));
    }
}
