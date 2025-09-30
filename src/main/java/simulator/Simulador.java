package simulator;

import org.yaml.snakeyaml.Yaml;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.*;

public class Simulador {

    private double tempoGlobal = 0.0;
    private final PriorityQueue<Event> agenda =
            new PriorityQueue<>();
    private final ArrayList<Fila> filas = new ArrayList<>();
    private final Gerador rng = new Gerador(96, 6000, 74644981083.0, 258.0);
    private double chegadaMin;
    private double chegadaMax;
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
            for (Map.Entry<Integer, Double> entry : f.getTempoPorOcupacao().entrySet()) {
                System.out.printf("  %d clientes: %.2f min%n",
                        entry.getKey(), entry.getValue());
            }
            System.out.println("  Perdas: " + f.getPerdas());
        }
    }

    public void carregarConfig() throws Exception {
        Yaml yaml = new Yaml();
        try (InputStream in = getClass().getResourceAsStream("/config.yml")) {
            Map<String, Object> root = yaml.load(in);

            // Parâmetros globais
            this.tempoGlobal = ((Number) root.get("tempoInicial")).doubleValue();
            this.maxEventos = ((Number) root.get("numeroAleatorios")).intValue();

            List<Map<String, Object>> nos = (List<Map<String, Object>>) root.get("nos");
            for (Map<String, Object> no : nos) {
                int id = ((Number) no.get("id")).intValue();
                int servidores = ((Number) no.get("servidores")).intValue();
                int capacidade = ((Number) no.get("capacidade")).intValue();
                double servicoMin = ((Number) no.get("servicoMin")).doubleValue();
                double servicoMax = ((Number) no.get("servicoMax")).doubleValue();

                Fila fila = new Fila(id, capacidade, servidores, servicoMin, servicoMax);

                // Rotas
                List<Map<String, Object>> rotas = (List<Map<String, Object>>) no.get("rotas");
                for (Map<String, Object> rota : rotas) {
                    int destino = ((Number) rota.get("destino")).intValue();
                    double prob = ((Number) rota.get("prob")).doubleValue();
                    fila.addRota(new Rota(destino, prob));
                }

                addFila(fila);

                // Se houver chegada externa, agenda a primeira
                if (no.containsKey("chegadaMin") && no.containsKey("chegadaMax")) {
                    this.chegadaMin = ((Number) no.get("chegadaMin")).doubleValue();
                    this.chegadaMax = ((Number) no.get("chegadaMax")).doubleValue();
                    agendarChegadaExterna(id);
                }
            }
        }
    }

    public static void main(String[] args) throws Exception {
        Simulador sim = new Simulador(0.0, 0.0); // valores temporários, serão sobrescritos pelo YAML
        sim.carregarConfig();                    // carrega config.yml e agenda chegada externa
        sim.executar();                          // inicia a simulação
    }

}

