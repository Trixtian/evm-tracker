package com.trycore.evmtracker.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.trycore.evmtracker.dto.request.ActivityRequestDTO;
import com.trycore.evmtracker.dto.response.ActivityEvmResponseDTO;
import com.trycore.evmtracker.dto.response.ActivityResponseDTO;
import com.trycore.evmtracker.entity.Activity;
import com.trycore.evmtracker.entity.Project;
import com.trycore.evmtracker.mapper.ActivityMapper;
import com.trycore.evmtracker.repository.ActivityRepository;
import com.trycore.evmtracker.repository.ProjectRepository;

import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;

/**
 * Activity use cases. Every operation is scoped to its owning project so a caller
 * cannot reach an activity through a project it does not belong to.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ActivityService {

    private static final String PROJECT_NOT_FOUND_TEMPLATE = "Project %d was not found";
    private static final String ACTIVITY_NOT_FOUND_TEMPLATE = "Activity %d was not found in project %d";

    private final ActivityRepository activityRepository;
    private final ProjectRepository projectRepository;
    private final ActivityMapper activityMapper;
    private final EvmCalculationService evmCalculationService;

    @Transactional
    public ActivityResponseDTO create(Long projectId, ActivityRequestDTO request) {
        Project project = requireProject(projectId);
        Activity activity = activityMapper.toEntity(request);
        activity.setProject(project);
        return activityMapper.toResponse(activityRepository.save(activity));
    }

    public List<ActivityEvmResponseDTO> findAllByProject(Long projectId) {
        requireProject(projectId);
        return activityRepository.findByProjectId(projectId).stream()
                .map(evmCalculationService::calculateActivityEvm)
                .toList();
    }

    public ActivityEvmResponseDTO findById(Long projectId, Long activityId) {
        return evmCalculationService.calculateActivityEvm(requireActivity(projectId, activityId));
    }

    @Transactional
    public ActivityResponseDTO update(Long projectId, Long activityId, ActivityRequestDTO request) {
        Activity activity = requireActivity(projectId, activityId);
        activityMapper.applyRequest(activity, request);
        return activityMapper.toResponse(activity);
    }

    @Transactional
    public void delete(Long projectId, Long activityId) {
        activityRepository.delete(requireActivity(projectId, activityId));
    }

    private Project requireProject(Long projectId) {
        return projectRepository.findById(projectId)
                .orElseThrow(() -> new EntityNotFoundException(PROJECT_NOT_FOUND_TEMPLATE.formatted(projectId)));
    }

    private Activity requireActivity(Long projectId, Long activityId) {
        return activityRepository.findByIdAndProjectId(activityId, projectId)
                .orElseThrow(() -> new EntityNotFoundException(
                        ACTIVITY_NOT_FOUND_TEMPLATE.formatted(activityId, projectId)));
    }
}
