package interpreter.model.stmt;

import interpreter.exceptions.MyException;
import interpreter.exceptions.StatementException;
import interpreter.model.PrgState;
import interpreter.model.exp.IExp;
import interpreter.model.type.BoolType;
import interpreter.model.value.BoolValue;
import interpreter.model.value.IValue;

import java.util.Optional;

public record IfStmt(IExp cond, IStmt thenS, IStmt elseS) implements IStmt {

    @Override
    public Optional<PrgState> execute(PrgState prgState) throws MyException {
        IValue val = cond.eval(prgState.getSymTable(), prgState.getHeap());
        if (!val.getType().equals(new BoolType())){
            throw new StatementException("Not a bool type");
        }
        boolean b = ((BoolValue) val).val();
        prgState.getExeStack().push(b ? thenS : elseS);
        return Optional.empty();
    }

    @Override
    public String toString() {
        return "if (" + cond + ") then (" + thenS + ") else (" + elseS + ")";
    }
}
