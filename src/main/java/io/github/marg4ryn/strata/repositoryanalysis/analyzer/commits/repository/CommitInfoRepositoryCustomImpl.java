package io.github.marg4ryn.strata.repositoryanalysis.analyzer.commits.repository;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.support.PageableExecutionUtils;
import io.github.marg4ryn.strata.repositoryanalysis.analyzer.commits.model.CommitInfo;

import java.util.List;

@RequiredArgsConstructor
public class CommitInfoRepositoryCustomImpl implements CommitInfoRepositoryCustom {

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Order.desc("date"), Sort.Order.desc("sequence"));

    private final MongoTemplate mongoTemplate;

    @Override
    public Page<CommitInfo> findPage(String analysisId, CommitFilter filter, Pageable pageable) {
        Query query = new Query(buildCriteria(analysisId, filter != null ? filter : CommitFilter.none()));

        long total = mongoTemplate.count(query, CommitInfo.class);

        query.with(NEWEST_FIRST)
                .skip(pageable.getOffset())
                .limit(pageable.getPageSize());
        query.fields().exclude("files");

        List<CommitInfo> commits = mongoTemplate.find(query, CommitInfo.class);
        return PageableExecutionUtils.getPage(commits, pageable, () -> total);
    }

    private Criteria buildCriteria(String analysisId, CommitFilter filter) {
        Criteria criteria = Criteria.where("analysisId").is(analysisId);

        if (filter.author() != null) {
            criteria.and("author").is(filter.author());
        }

        if (filter.path() != null) {
            criteria.and("files.path").regex("^" + escapeRegex(filter.path()) + "(/|$)");
        }

        if (filter.from() != null || filter.to() != null) {
            Criteria day = criteria.and("day");
            if (filter.from() != null) day.gte(filter.from().toString());
            if (filter.to() != null) day.lte(filter.to().toString());
        }

        if (filter.query() != null) {
            criteria.and("message").regex(escapeRegex(filter.query()), "i");
        }

        if (Boolean.FALSE.equals(filter.merges())) {
            criteria.and("merge").is(false);
        }

        return criteria;
    }

    private static String escapeRegex(String text) {
        StringBuilder escaped = new StringBuilder(text.length() + 8);
        for (char c : text.toCharArray()) {
            if ("\\^$.|?*+()[]{}".indexOf(c) >= 0) {
                escaped.append('\\');
            }
            escaped.append(c);
        }
        return escaped.toString();
    }

}
