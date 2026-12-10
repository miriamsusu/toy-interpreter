package interpreter.model;

import interpreter.exceptions.MyException;
import interpreter.exceptions.StatementException;
import interpreter.model.exp.ValueExp;
import interpreter.model.stmt.CompStmt;
import interpreter.model.stmt.ForkStmt;
import interpreter.model.stmt.NopStmt;
import interpreter.model.stmt.PrintStmt;
import interpreter.model.value.IntValue;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class PrgStateTest {

    // ---------- id ----------

    @Test
    void twoProgramStatesHaveDifferentIds() {
        PrgState a = PrgState.of(new NopStmt());
        PrgState b = PrgState.of(new NopStmt());
        assertNotEquals(a.getId(), b.getId());
    }

    @Test
    void idsAreGivenInIncreasingOrder() {
        PrgState a = PrgState.of(new NopStmt());
        PrgState b = PrgState.of(new NopStmt());
        assertTrue(b.getId() > a.getId());
    }

    @Test
    void theIdDoesNotChangeAfterSteps() throws MyException {
        PrgState state = PrgState.of(new CompStmt(new NopStmt(), new NopStmt()));
        int id = state.getId();
        state.oneStep();
        state.oneStep();
        assertEquals(id, state.getId());
    }

    @Test
    void idsAreUniqueWhenCreatedFromManyThreadsAtOnce() throws Exception {
        // newId() is static synchronized: no two states may get the same id
        ExecutorService pool = Executors.newFixedThreadPool(8);
        try {
            List<Callable<Integer>> tasks = IntStream.range(0, 1000)
                    .mapToObj(i -> (Callable<Integer>) () -> PrgState.of(new NopStmt()).getId())
                    .toList();
            Set<Integer> ids = new HashSet<>();
            for (Future<Integer> f : pool.invokeAll(tasks))
                ids.add(f.get());
            assertEquals(1000, ids.size());
        } finally {
            pool.shutdownNow();
        }
    }

    // ---------- isNotCompleted ----------

    @Test
    void aNewProgramIsNotCompleted() {
        assertTrue(PrgState.of(new NopStmt()).isNotCompleted());
    }

    @Test
    void aProgramWithAnEmptyStackIsCompleted() throws MyException {
        PrgState state = PrgState.of(new NopStmt());
        state.oneStep();
        assertFalse(state.isNotCompleted());
    }

    // ---------- oneStep ----------

    @Test
    void oneStepExecutesExactlyOneStatement() throws MyException {
        // (print(1); print(2)): the first step only splits the CompStmt
        PrgState state = PrgState.of(new CompStmt(new PrintStmt(new ValueExp(new IntValue(1))),
                new PrintStmt(new ValueExp(new IntValue(2)))));
        state.oneStep();
        assertEquals(0, state.getOut().size());
        assertEquals(2, state.getExeStack().toList().size());
        state.oneStep();
        assertEquals(List.of(new IntValue(1)), state.getOut().toList());
        assertEquals(1, state.getExeStack().toList().size());
    }

    @Test
    void oneStepReturnsEmptyForAnOrdinaryStatement() throws MyException {
        assertTrue(PrgState.of(new NopStmt()).oneStep().isEmpty());
    }

    @Test
    void oneStepReturnsTheChildForAFork() throws MyException {
        PrgState state = PrgState.of(new ForkStmt(new NopStmt()));
        var child = state.oneStep();
        assertTrue(child.isPresent());
        assertTrue(child.get().isNotCompleted());
    }

    @Test
    void oneStepOnEmptyStackThrows() {
        PrgState state = PrgState.of(new NopStmt());
        state.getExeStack().pop();
        var ex = assertThrows(StatementException.class, state::oneStep);
        assertEquals("program state stack is empty", ex.getMessage());
    }

    // ---------- log ----------

    @Test
    void theLogStartsWithTheId() {
        PrgState state = PrgState.of(new NopStmt());
        assertTrue(state.toLogString().startsWith("Id: " + state.getId() + "\n"));
    }

    @Test
    void theScreenDisplayStartsWithTheId() {
        PrgState state = PrgState.of(new NopStmt());
        assertTrue(state.toString().startsWith("Id: " + state.getId() + "\n"));
    }
}
