package simulator;

import java.io.InputStream;
import java.util.*;

public class Simulador {

    private double tempoGlobal = 0.0;
    private final PriorityQueue<Event> agenda =
            new PriorityQueue<>();
    private final ArrayList<Fila> filas = new ArrayList<>();
    private final Gerador rng = new Gerador(96, 6000, 74644981083.0, 258.0);
    private final double chegadaMin;
    private final double chegadaMax;
    private int maxEventos = 100000;

    public Simulador(double chegadaMin, double chegadaMax) {
        this.chegadaMin = chegadaMin;
        this.chegadaMax = chegadaMax;
    }

    public void addFila(Fila f) { filas.add(f); }

    /** Agenda a primeira chegada externa para a fila indicada */
    public void agendarChegadaExterna(int idFila) {
        double dt = chegadaMin + (chegadaMax - chegadaMin) * rng.next();
        agenda.add(new Event(tempoGlobal + dt, Event.Type.CHEGADA, -1, idFila));
    }

    public void executar() {
        int processados = 0;
        while (!agenda.isEmpty() && processados < maxEventos) {
            Event ev = agenda.poll();
            double elapsed = ev.getTime() - tempoGlobal;
            // acumula tempo em cada fila
            for (Fila f : filas) f.acumulaTempo(elapsed);
            tempoGlobal = ev.getTime();

            switch (ev.getType()) {
                case CHEGADA -> chegada(ev);
                case SAIDA   -> saida(ev);
            }
            processados++;
        }
        relatorio();
    }

    private void chegada(Event e) {
        Fila f = filas.get(e.getDestino());
        if (f.getClientes() < f.getCapacidade()) {
            f.incrementaClientes();
            if (f.getClientes() <= f.getServidores())
                agenda.add(new Event(
                        tempoGlobal + f.sorteiaTempoServico(rng),
                        Event.Type.SAIDA, f.getId(), f.getId()
                ));
        } else {
            f.addPerda();
        }
        // agenda próxima chegada externa para esta fila se for a fila de entrada
        if (e.getOrigem() == -1)
            agendarChegadaExterna(f.getId());
    }

    private void saida(Event e) {
        Fila f = filas.get(e.getOrigem());
        f.decrementaClientes();
        if (f.getClientes() >= f.getServidores())
            agenda.add(new Event(
                    tempoGlobal + f.sorteiaTempoServico(rng),
                    Event.Type.SAIDA, f.getId(), f.getId()
            ));

        // roteamento
        double u = rng.next();
        double acum = 0.0;
        for (Rota r : f.getRotas()) {
            acum += r.probabilidade();
            if (u < acum) {
                int destino = r.destinoId();
                if (destino >= 0) { // vai para outra fila
                    agenda.add(new Event(
                            tempoGlobal,
                            Event.Type.CHEGADA,
                            f.getId(),
                            destino
                    ));
                }
                break;
            }
        }
    }

    private void relatorio() {
        System.out.printf("Tempo total: %.2f min%n", tempoGlobal);
        for (Fila f : filas) {
            System.out.println("Fila " + f.getId());
            for (int i = 0; i < f.getTempoPorOcupacao().length; i++) {
                System.out.printf("  %d clientes: %.2f min%n",
                        i, f.getTempoPorOcupacao()[i]);
            }
            System.out.println("  Perdas: " + f.getPerdas());
        }
    }

    public void carregarConfig() throws Exception {
        // abre o config.yml que está em src/main/resources
        try (InputStream in = getClass().getResourceAsStream("/config.yml")) {
            if (in == null) {
                throw new IllegalStateException("Arquivo config.yml não encontrado no classpath");
            }

            // se estiver usando SnakeYAML, por exemplo:
            // Yaml yaml = new Yaml();
            // Map<String,Object> dados = yaml.load(in);
            // System.out.println(dados);

            // ou apenas para testar:
            String texto = new String(in.readAllBytes());
            System.out.println(texto);
        }
    }

    public static void main(String[] args) throws Exception {
        Simulador sim = new Simulador(2.0, 4.0);
        sim.carregarConfig();
    }
}

