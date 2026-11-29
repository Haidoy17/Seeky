package mz.bam.seeky.android;

import java.util.*;

/** 5.63 · Alarmes das tarefas: when a reminder rings again and how it is written under the task. */
public final class TaskTime563Test {
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); System.out.println("PASS " + what); }
    public static void main(String[] args) {
        TimeZone z = TimeZone.getTimeZone("Africa/Maputo"); Calendar c = Calendar.getInstance(z); c.clear(); c.set(2026, Calendar.NOVEMBER, 26, 12, 56);
        long thursday = c.getTimeInMillis(), day = 86_400_000L;
        check(TaskTime.next(thursday, TaskTime.ONCE, thursday - 1000, z) == thursday, "uma vez: ainda à frente");
        check(TaskTime.next(thursday, TaskTime.ONCE, thursday + 1000, z) == -1, "uma vez: já passou, não volta");
        check(TaskTime.next(thursday, TaskTime.DAILY, thursday + 1000, z) == thursday + day, "todos os dias: amanhã à mesma hora");
        check(TaskTime.next(thursday, TaskTime.WEEKDAYS, thursday + day + 1000, z) == thursday + 4 * day, "segunda a sexta: de sexta salta para segunda");
        check(TaskTime.next(thursday, TaskTime.WEEKLY, thursday + 1000, z) == thursday + 7 * day, "todas as semanas: a mesma hora daqui a 7 dias");
        check(TaskTime.next(thursday, TaskTime.DAILY, thursday + 400 * day + 5, z) == thursday + 401 * day, "um alarme antigo salta para o próximo dia");
        c.clear(); c.set(2026, Calendar.NOVEMBER, 28, 9, 0); long saturday = c.getTimeInMillis();
        check(TaskTime.next(saturday, TaskTime.WEEKDAYS, saturday - 5000, z) == saturday + 2 * day, "segunda a sexta marcado para sábado toca na segunda");
        String label = TaskTime.label(thursday, TaskTime.WEEKDAYS, z, new Locale("pt", "PT"));
        check(label.equals("quinta, 26/11/2026 12:56 · Segunda a sexta"), "como aparece debaixo da tarefa: " + label);
        check(TaskTime.repeats(TaskTime.WEEKLY) && !TaskTime.repeats(TaskTime.ONCE) && !TaskTime.repeats("outra"), "o que repete");
        check(TaskTime.name("daily").equals("Todos os dias") && TaskTime.name("?").equals("Uma vez"), "nomes");
    }
}
