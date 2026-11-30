package com.example.vnollxonlinejudge.service;

import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface ProblemTagService {
    List<String> getTagNames(Long problemId);
    Map<Long, List<String>> getTagNamesByProblemIds(Collection<Long> problemIds);
    void deleteRelated(String name);
    void deleteTagByProblem(Long problemId);
    void addRelated(String name,Long problemId);
    void addRelatedTags(List<String> names,Long problemId);
    List<Long> getProblemByTag(String name);
}
