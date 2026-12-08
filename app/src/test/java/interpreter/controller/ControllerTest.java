package interpreter.controller;

import interpreter.exceptions.MyException;
import interpreter.exceptions.StatementException;
import interpreter.model.PrgState;
import interpreter.model.exp.ValueExp;
import interpreter.model.stmt.AssignStmt;
import interpreter.model.stmt.CompStmt;
import interpreter.model.stmt.IStmt;
import interpreter.model.stmt.NewStmt;
import interpreter.model.stmt.NopStmt;
import interpreter.model.stmt.VarDeclStmt;
import interpreter.model.type.IntType;
import interpreter.model.type.RefType;
import interpreter.model.value.IntValue;
import interpreter.model.value.RefValue;
import interpreter.repository.Repository;
import interpreter.view.Examples;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class ControllerTest {
    @TempDir
    Path dir;

    private String logFile() {
        return dir.resolve("log.txt").toString();
    }

    private PrgState run(IStmt program) throws MyException, InterruptedException {
        PrgState state = PrgState.of(program);
        new Controller(new Repository(state, logFile()), false).allStep();   // display off
        return state;
    }

    @Test
    void example1PrintsTwo() throws Exception {
        PrgState state = run(Examples.EX1);
        assertTrue(state.getExeStack().isEmpty());
        assertEquals(1, state.getOut().size());
        assertEquals(new IntValue(2), state.getOut().get(0));
    }

    @Test
    void example2PrintsEighteen() throws Exception {
        PrgState state = run(Examples.EX2);
        assertTrue(state.getExeStack().isEmpty());
        assertEquals(1, state.getOut().size());
        assertEquals(new IntValue(18), state.getOut().get(0));
    }

    @Test
    void example3PrintsTwo() throws Exception {
        PrgState state = run(Examples.EX3);
        assertTrue(state.getExeStack().isEmpty());
        assertEquals(1, state.getOut().size());
        assertEquals(new IntValue(2), state.getOut().get(0));
    }

    @Test
    void example1HasFinalSymTable() throws Exception {
        PrgState state = run(Examples.EX1);
        assertEquals(new IntValue(2), state.getSymTable().lookup("v"));
    }

    @Test
    void fileExampleReadsBothNumbersAndClosesTheFile() throws Exception {
        Path in = dir.resolve("test.in");
        Files.writeString(in, "15\n50\n");
        PrgState state = run(Examples.fileExample(in.toString()));
        assertEquals(2, state.getOut().size());
        assertEquals(new IntValue(15), state.getOut().get(0));
        assertEquals(new IntValue(50), state.getOut().get(1));
        assertTrue(state.getFileTable().toMap().isEmpty());
    }

    @Test
    void fileExampleWithAnEmptyFilePrintsZeroTwice() throws Exception {
        Path in = dir.resolve("empty.in");
        Files.writeString(in, "");
        PrgState state = run(Examples.fileExample(in.toString()));
        assertEquals(2, state.getOut().size());
        assertEquals(new IntValue(0), state.getOut().get(0));
        assertEquals(new IntValue(0), state.getOut().get(1));
        assertTrue(state.getFileTable().toMap().isEmpty());
    }

    @Test
    void example5PrintsFive() throws Exception {
        PrgState state = run(Examples.EX5);
        assertTrue(state.getExeStack().isEmpty());
        assertEquals(1, state.getOut().size());
        assertEquals(new IntValue(5), state.getOut().get(0));
    }

    @Test
    void logFileContainsTheFourSectionsInOrder() throws Exception {
        run(Examples.EX1);
        String log = Files.readString(dir.resolve("log.txt"));
        int a = log.indexOf("ExeStack:"), b = log.indexOf("SymTable:"),
                c = log.indexOf("Out:"), d = log.indexOf("FileTable:");
        assertTrue(0 <= a && a < b && b < c && c < d);
    }

    @Test
    void logFileHasTheHeapSectionAfterFileTable() throws Exception {
        run(Examples.EX1);
        String log = Files.readString(dir.resolve("log.txt"));
        assertTrue(log.indexOf("FileTable:") < log.indexOf("Heap:"));
    }

    @Test
    void logFileHasTwoStatesPerStepForOneThread() throws Exception {
        // 5 steps: two CompStmt splits, the declaration, the assignment, the print;
        // oneStepForAllPrg logs every thread before and after each step (A5)
        run(Examples.EX1);
        String log = Files.readString(dir.resolve("log.txt"));
        assertEquals(2 * 5, log.split("ExeStack:", -1).length - 1);
    }

    // ---------- the heap and while examples (A4) ----------

    @Test
    void example6PrintsTheReferences() throws Exception {
        PrgState state = run(Examples.EX6);
        assertEquals(Map.of(1, new IntValue(20), 2, new RefValue(1, new IntType())),
                state.getHeap().getContent());
        assertEquals(new RefValue(1, new IntType()), state.getSymTable().lookup("v"));
        assertEquals(new RefValue(2, new RefType(new IntType())), state.getSymTable().lookup("a"));
        assertEquals(List.of(new RefValue(1, new IntType()), new RefValue(2, new RefType(new IntType()))),
                state.getOut().toList());
    }

    @Test
    void example7PrintsTwentyAndTwentyFive() throws Exception {
        PrgState state = run(Examples.EX7);
        assertEquals(Map.of(1, new IntValue(20), 2, new RefValue(1, new IntType())),
                state.getHeap().getContent());
        assertEquals(List.of(new IntValue(20), new IntValue(25)), state.getOut().toList());
    }

    @Test
    void example8PrintsTwentyAndThirtyFive() throws Exception {
        PrgState state = run(Examples.EX8);
        assertEquals(Map.of(1, new IntValue(30)), state.getHeap().getContent());
        assertEquals(new RefValue(1, new IntType()), state.getSymTable().lookup("v"));
        assertEquals(List.of(new IntValue(20), new IntValue(35)), state.getOut().toList());
    }

    @Test
    void example9PrintsTwentyWithTheSafeCollector() throws Exception {
        PrgState state = run(Examples.EX9);
        assertEquals(List.of(new IntValue(20)), state.getOut().toList());
    }

    @Test
    void example10PrintsFourDownToZero() throws Exception {
        PrgState state = run(Examples.EX10);
        assertEquals(List.of(new IntValue(4), new IntValue(3), new IntValue(2), new IntValue(1), new IntValue(0)),
                state.getOut().toList());
    }

    // ---------- fork (A5) ----------

    @Test
    void example11ForkSharesTheHeapButNotTheSymTable() throws Exception {
        PrgState main = run(Examples.EX11);
        // the main thread prints 10 then rH(a) = 30 (the child already wrote it),
        // the child prints its own v = 32 and then 30
        assertEquals(List.of(new IntValue(10), new IntValue(30), new IntValue(32), new IntValue(30)),
                main.getOut().toList());
        assertEquals(new IntValue(10), main.getSymTable().lookup("v"));   // the child's v = 32 did not leak
        assertEquals(Map.of(1, new IntValue(30)), main.getHeap().getContent());
    }

    @Test
    void forkCreatesAChildWithACopyOfTheSymTable() throws MyException {
        PrgState parent = PrgState.of(new NopStmt());
        parent.getSymTable().put("v", new IntValue(1));
        PrgState child = new interpreter.model.stmt.ForkStmt(new NopStmt()).execute(parent).orElseThrow();
        child.getSymTable().update("v", new IntValue(2));
        assertEquals(new IntValue(1), parent.getSymTable().lookup("v"));
        assertSame(parent.getHeap(), child.getHeap());
        assertSame(parent.getOut(), child.getOut());
        assertSame(parent.getFileTable(), child.getFileTable());
        assertNotEquals(parent.getId(), child.getId());
    }

    @Test
    void garbageCollectorRemovesAnUnreachableLocation() throws Exception {
        // Ref int v; new(v, 20); new(v, 30); nop: location 1 becomes garbage.
        // In A5 the GC runs BEFORE each step, so a last statement (nop) is needed
        // for a collection to happen after the second new.
        IStmt program = new CompStmt(new VarDeclStmt("v", new RefType(new IntType())),
                new CompStmt(new NewStmt("v", new ValueExp(new IntValue(20))),
                        new CompStmt(new NewStmt("v", new ValueExp(new IntValue(30))),
                                new NopStmt())));
        PrgState state = run(program);
        assertEquals(Map.of(2, new IntValue(30)), state.getHeap().getContent());
    }

    @Test
    void oneStepExecutesOnlyTheTopStatement() throws MyException {
        PrgState state = PrgState.of(new NopStmt());
        state.oneStep();
        assertTrue(state.getExeStack().isEmpty());
    }

    @Test
    void oneStepOnEmptyStackThrows() throws MyException {
        PrgState state = PrgState.of(new NopStmt());
        state.getExeStack().pop();   // empty the stack
        var ex = assertThrows(StatementException.class, state::oneStep);
        assertEquals("program state stack is empty", ex.getMessage());
    }

    @Test
    void errorInProgramIsPropagated() {
        IStmt bad = new AssignStmt("undeclared", new ValueExp(new IntValue(1)));
        assertThrows(StatementException.class, () -> run(bad));
    }
}
