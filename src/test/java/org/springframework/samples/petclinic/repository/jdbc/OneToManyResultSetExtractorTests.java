package org.springframework.samples.petclinic.repository.jdbc;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.dao.IncorrectResultSizeDataAccessException;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.samples.petclinic.repository.jdbc.OneToManyResultSetExtractor.ExpectedResults;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/**
 * Tests for the row grouping logic of {@link OneToManyResultSetExtractor}, exercised through a minimal
 * root/child extractor over a stubbed {@link ResultSet}.
 */
class OneToManyResultSetExtractorTests {

    @Test
    void shouldGroupChildRowsUnderTheirRoot() throws SQLException {
        ResultSet rs = resultSet(
            row(1, 1, "first"),
            row(1, 1, "second"),
            row(2, 2, "third"));

        List<Root> roots = new TestExtractor(null).extractData(rs);

        assertThat(roots).extracting(root -> root.id).containsExactly(1, 2);
        assertThat(roots.get(0).children).containsExactly("first", "second");
        assertThat(roots.get(1).children).containsExactly("third");
    }

    @Test
    void shouldReturnRootWithoutChildrenWhenForeignKeyIsNull() throws SQLException {
        ResultSet rs = resultSet(
            row(1, null, null),
            row(2, 2, "only child"));

        List<Root> roots = new TestExtractor(null).extractData(rs);

        assertThat(roots).extracting(root -> root.id).containsExactly(1, 2);
        assertThat(roots.get(0).children).isEmpty();
        assertThat(roots.get(1).children).containsExactly("only child");
    }

    @Test
    void shouldReturnEmptyListForEmptyResultSet() throws SQLException {
        assertThat(new TestExtractor(null).extractData(resultSet())).isEmpty();
        assertThat(new TestExtractor(ExpectedResults.ONE_OR_NONE).extractData(resultSet())).isEmpty();
    }

    @Test
    void shouldRejectMoreThanOneRootWhenAtMostOneExpected() throws SQLException {
        assertThatExceptionOfType(IncorrectResultSizeDataAccessException.class).isThrownBy(() ->
            new TestExtractor(ExpectedResults.ONE_OR_NONE)
                .extractData(resultSet(row(1, 1, "a"), row(2, 2, "b"))));

        assertThatExceptionOfType(IncorrectResultSizeDataAccessException.class).isThrownBy(() ->
            new TestExtractor(ExpectedResults.ONE_AND_ONLY_ONE)
                .extractData(resultSet(row(1, 1, "a"), row(2, 2, "b"))));
    }

    @Test
    void shouldRejectEmptyResultWhenAtLeastOneExpected() {
        assertThatExceptionOfType(IncorrectResultSizeDataAccessException.class).isThrownBy(() ->
            new TestExtractor(ExpectedResults.AT_LEAST_ONE).extractData(resultSet()));

        assertThatExceptionOfType(IncorrectResultSizeDataAccessException.class).isThrownBy(() ->
            new TestExtractor(ExpectedResults.ONE_AND_ONLY_ONE).extractData(resultSet()));
    }

    @Test
    void shouldAcceptSeveralRootsByDefault() throws SQLException {
        List<Root> roots = new TestExtractor(ExpectedResults.ANY)
            .extractData(resultSet(row(1, 1, "a"), row(2, 2, "b"), row(3, 3, "c")));

        assertThat(roots).hasSize(3);
    }

    @Test
    void shouldRejectMissingRowMappers() {
        RowMapper<String> childMapper = (rs, rowNum) -> rs.getString("child");

        assertThatIllegalArgumentException()
            .isThrownBy(() -> new TestExtractor(null, childMapper, ExpectedResults.ANY));
        assertThatIllegalArgumentException()
            .isThrownBy(() -> new TestExtractor((rs, rowNum) -> new Root(1), null, ExpectedResults.ANY));
    }

    private static final class Root {

        private final int id;

        private final List<String> children = new ArrayList<>();

        Root(int id) {
            this.id = id;
        }
    }

    private static class TestExtractor extends OneToManyResultSetExtractor<Root, String, Integer> {

        TestExtractor(ExpectedResults expectedResults) {
            super((rs, rowNum) -> new Root(rs.getInt("id")), (rs, rowNum) -> rs.getString("child"), expectedResults);
        }

        TestExtractor(RowMapper<Root> rootMapper, RowMapper<String> childMapper, ExpectedResults expectedResults) {
            super(rootMapper, childMapper, expectedResults);
        }

        @Override
        protected Integer mapPrimaryKey(ResultSet rs) throws SQLException {
            return rs.getInt("id");
        }

        @Override
        protected Integer mapForeignKey(ResultSet rs) throws SQLException {
            Object fk = rs.getObject("fk");
            return fk == null ? null : rs.getInt("fk");
        }

        @Override
        protected void addChild(Root root, String child) {
            root.children.add(child);
        }
    }

    private static Map<String, Object> row(Integer id, Integer fk, String child) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", id);
        row.put("fk", fk);
        row.put("child", child);
        return row;
    }

    /**
     * Minimal cursor over pre-built rows: only the accessors used by the extractor under test are stubbed.
     */
    @SafeVarargs
    private static ResultSet resultSet(Map<String, Object>... rows) throws SQLException {
        List<Map<String, Object>> content = Arrays.asList(rows);
        int[] cursor = {-1};
        ResultSet rs = mock(ResultSet.class);
        given(rs.next()).willAnswer(invocation -> ++cursor[0] < content.size());
        given(rs.getObject(anyString()))
            .willAnswer(invocation -> content.get(cursor[0]).get(invocation.getArgument(0, String.class)));
        given(rs.getInt(anyString())).willAnswer(invocation -> {
            Object value = content.get(cursor[0]).get(invocation.getArgument(0, String.class));
            return value == null ? 0 : value;
        });
        given(rs.getString(anyString()))
            .willAnswer(invocation -> content.get(cursor[0]).get(invocation.getArgument(0, String.class)));
        return rs;
    }

}
