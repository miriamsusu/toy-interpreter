package interpreter.controller;

import interpreter.exceptions.StatementException;
import interpreter.model.PrgState;
import interpreter.model.exp.ReadHeapExp;
import interpreter.model.exp.ValueExp;
import interpreter.model.exp.VarExp;
import interpreter.model.stmt.*;
import interpreter.model.type.IntType;
import interpreter.model.type.RefType;
import interpreter.model.value.IntValue;
import interpreter.repository.Repository;
import interpreter.view.Examples;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

// A5: the Controller with several threads (removeCompletedPrg, allStep, GC roots, log).
class ControllerThreadsTest {
    @TempDir
    Path dir;

    private Path log() { return dir.resolve("log.txt"); }

    private Controller controllerFor(PrgState state) throws Exception {
        return new Controller(new Repository(state, log().toString()), false);
    }

    private static IStmt seq(IStmt... stmts) {
        IStmt result = stmts[stmts.length - 1];
        for (int i = stmts.length - 2; i >= 0; i--)
            result = new CompStmt(stmts[i], result);
        return result;
    }

    // ---------- removeCompletedPrg ----------

    @Test
    void removeCompletedPrgKeepsOnlyTheRunningThreads() throws Exception {
        PrgState running = PrgState.of(new NopStmt());
        PrgState finished = PrgState.of(new NopStmt());
        finished.getExeStack().pop();
        Controller controller = controllerFor(running);
        List<PrgState> result = controller.removeCompletedPrg(new ArrayList<>(List.of(running, finished)));
        assertEquals(List.of(running), result);
    }

    @Test
    void removeCompletedPrgOfOnlyFinishedThreadsIsEmpty() throws Exception {
        PrgState finished = PrgState.of(new NopStmt());
        finished.getExeStack().pop();
        assertTrue(controllerFor(finished).removeCompletedPrg(List.of(finished)).isEmpty());
    }

    // ---------- allStep with fork ----------

    @Test
    void allStepRunsTheParentAndTheChildToTheEnd() throws Exception {
        PrgState main = PrgState.of(Examples.EX11);
        Controller controller = controllerFor(main);
        controller.allStep();
        assertFalse(main.isNotCompleted());
        assertEquals(4, main.getOut().size());            // 2 prints from each thread
    }

    @Test
    void theChildIsAddedToTheRepository() throws Exception {
        // fork(print(1)); print(2): after the fork step the repository holds 2 threads
        PrgState main = PrgState.of(new ForkStmt(new PrintStmt(new ValueExp(new IntValue(1)))));
        Repository repo = new Repository(main, log().toString());
        new Controller(repo, false).allStep();
        String logText = Files.readString(log());
        assertTrue(logText.contains("Id: " + main.getId()));
        assertTrue(logText.contains("Id: " + (main.getId() + 1)), "the child must be logged");
        assertEquals(List.of(new IntValue(1)), main.getOut().toList());
    }

    @Test
    void aForkInsideAForkCreatesThreeThreads() throws Exception {
        // fork(fork(print(3)); print(2)); print(1)
        IStmt program = seq(
                new ForkStmt(seq(new ForkStmt(new PrintStmt(new ValueExp(new IntValue(3)))),
                        new PrintStmt(new ValueExp(new IntValue(2))))),
                new PrintStmt(new ValueExp(new IntValue(1))));
        PrgState main = PrgState.of(program);
        controllerFor(main).allStep();
        assertEquals(3, main.getOut().size());
        assertTrue(main.getOut().toList().containsAll(
                List.of(new IntValue(1), new IntValue(2), new IntValue(3))));
        long threads = Files.readString(log()).lines()
                .filter(l -> l.startsWith("Id: ")).distinct().count();
        assertEquals(3, threads);
    }

    @Test
    void anErrorInTheChildStopsTheProgramWithTheSameMessage() throws Exception {
        // the child assigns to an undeclared variable: the original StatementException
        // must come out of allStep (unwrapped from the ExecutionException)
        PrgState main = PrgState.of(seq(
                new ForkStmt(new AssignStmt("undeclared", new ValueExp(new IntValue(1)))),
                new NopStmt(), new NopStmt()));
        var ex = assertThrows(StatementException.class, () -> controllerFor(main).allStep());
        assertTrue(ex.getMessage().contains("undeclared"));
    }

    // ---------- garbage collector with several threads ----------

    @Test
    void theGcKeepsAnAddressThatOnlyTheChildStillUses() throws Exception {
        // Ref int a; new(a, 5); fork(nop; nop; print(rH(a))); new(a, 7)
        // After new(a, 7) the parent no longer reaches address 1, but the child's copy
        // of the SymTable still does, so address 1 must survive and the child prints 5.
        IStmt program = seq(
                new VarDeclStmt("a", new RefType(new IntType())),
                new NewStmt("a", new ValueExp(new IntValue(5))),
                new ForkStmt(seq(new NopStmt(), new NopStmt(), new NopStmt(), new NopStmt(),
                        new PrintStmt(new ReadHeapExp(new VarExp("a"))))),
                new NewStmt("a", new ValueExp(new IntValue(7))));
        PrgState main = PrgState.of(program);
        controllerFor(main).allStep();
        assertEquals(List.of(new IntValue(5)), main.getOut().toList());
    }

    @Test
    void theGcRemovesAnAddressNoThreadUses() throws Exception {
        // Ref int a; new(a, 5); new(a, 7); nop: address 1 is garbage for everyone
        IStmt program = seq(
                new VarDeclStmt("a", new RefType(new IntType())),
                new NewStmt("a", new ValueExp(new IntValue(5))),
                new NewStmt("a", new ValueExp(new IntValue(7))),
                new NopStmt());
        PrgState main = PrgState.of(program);
        controllerFor(main).allStep();
        assertEquals(Map.of(2, new IntValue(7)), main.getHeap().getContent());
    }

    // ---------- log ----------

    @Test
    void theLogShowsBothThreadsOfTheForkExample() throws Exception {
        PrgState main = PrgState.of(Examples.EX11);
        controllerFor(main).allStep();
        String logText = Files.readString(log());
        assertTrue(logText.contains("Id: " + main.getId() + "\n"));
        assertTrue(logText.contains("Id: " + (main.getId() + 1) + "\n"));
    }
}
