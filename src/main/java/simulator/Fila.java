package simulator;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Fila {

    private final int id;
    private final int capacidade;
    private final int servidores;
    private final double tempoServicoMin;
    private final double tempoServicoMax;

    private int clientes = 0;
    private final Map<Integer, Double> tempoPorOcupacao = new HashMap<>();
    private int perdas = 0;

    private final List<Rota> rotas = new ArrayList<>();

    public Fila(int id, int capacidade, int servidores,
                double tMin, double tMax) {
        this.id = id;
        this.capacidade = capacidade;
        this.servidores = servidores;
        this.tempoServicoMin = tMin;
        this.tempoServicoMax = tMax;
            }

    public int getId() { return id; }
    public int getClientes() { return clientes; }
    public int getCapacidade() { return capacidade; }
    public int getServidores() { return servidores; }
    public Map<Integer, Double> getTempoPorOcupacao() {
        return tempoPorOcupacao;
    }
    public int getPerdas() { return perdas; }
    public List<Rota> getRotas() { return rotas; }

    public void addRota(Rota r) { rotas.add(r); }

    public void incrementaClientes() { clientes++; }
    public void decrementaClientes() { clientes--; }
    public void addPerda() { perdas++; }

    public void acumulaTempo(double elapsed) {
        tempoPorOcupacao.merge(clientes, elapsed, Double::sum);
    }

    public double sorteiaTempoServico(Gerador rng) {
        return tempoServicoMin +
                (tempoServicoMax - tempoServicoMin) * rng.next();
    }
}

