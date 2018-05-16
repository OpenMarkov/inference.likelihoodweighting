/*
 * Copyright (c) CISIAD, UNED, Spain,  2018. Licensed under the GPLv3 licence
 * Unless required by applicable law or agreed to in writing,
 * this code is distributed on an "AS IS" basis,
 * WITHOUT WARRANTIES OF ANY KIND.
 */
package org.openmarkov.inference.likelihoodWeighting;

import org.openmarkov.core.exception.*;
import org.openmarkov.core.inference.InferenceAlgorithm;
import org.openmarkov.core.inference.tasks.Propagation;
import org.openmarkov.core.model.graph.Link;
import org.openmarkov.core.model.network.EvidenceCase;
import org.openmarkov.core.model.network.Finding;
import org.openmarkov.core.model.network.Node;
import org.openmarkov.core.model.network.NodeType;
import org.openmarkov.core.model.network.ProbNet;
import org.openmarkov.core.model.network.ProbNetOperations;
import org.openmarkov.core.model.network.Variable;
import org.openmarkov.core.model.network.constraint.PNConstraint;
import org.openmarkov.core.model.network.modelUncertainty.XORShiftRandom;
import org.openmarkov.core.model.network.potential.Potential;
import org.openmarkov.core.model.network.potential.PotentialRole;
import org.openmarkov.core.model.network.potential.StrategyTree;
import org.openmarkov.core.model.network.potential.TablePotential;
import org.openmarkov.core.model.network.potential.operation.DiscretePotentialOperations;
import org.openmarkov.core.model.network.type.BayesianNetworkType;
import org.openmarkov.core.model.network.type.NetworkType;
import org.openmarkov.core.model.network.type.TuningNetworkType;

import java.util.*;

/**
 * Father of likelihood wieghting and logic sampling for bayesian networks. It reunites its many similarities.
 *
 * @author ibermejo
 * @author fjdiez
 * @author iagoparis
 * @version 1.0
 */

public abstract class StochasticPropagation extends InferenceAlgorithm implements Propagation {

    private static final int DEFAULT_SAMPLE_SIZE = 10000; // Default sample size
    private int sampleSize;

    public Stopwatch stopwatch;
    private double algorithmExecutionTime = 0;



    private List<Variable> variablesOfInterest;
    private List<Variable> variablesToSample;

    /**
     * Should the algorithm store samples (e. g. for printing purposes).
     */
    private boolean storingSamples;
    private double[][] samples;

    private HashMap<Variable, TablePotential> lastPosteriorValues;

    /**
     * Sum of every weight computed
     */
    private double accumulatedWeight;

    /**
     * Number of samples in which the weight is non-null
     */
    private int positiveSampleCount;

    private EvidenceCase postResolutionEvidence;



    public StochasticPropagation(ProbNet probNet) throws NotEvaluableNetworkException {
        super(probNet);
        this.variablesOfInterest = probNet.getVariables();
        this.sampleSize = DEFAULT_SAMPLE_SIZE;
        this.postResolutionEvidence = new EvidenceCase();
        this.stopwatch = new Stopwatch();
        this.storingSamples = false;
    }


    @Override
    protected List<NetworkType> getPossibleNetworkTypes() {
        List<NetworkType> possibleNetworkTypes = new ArrayList<>();
        possibleNetworkTypes.add(BayesianNetworkType.getUniqueInstance());
        return possibleNetworkTypes;
    }

    @Override
    protected List<PNConstraint> getAdditionalConstraints() {
        return new ArrayList<>();
    }



    /**
     * Propagates the evidence through the net using a stochastic propagation algorithm. Specific functions of
     * the algortihm are polymorphed.
     * It returns the posterior potentials and stores them in lastPosteriorValues attribute. It also stores the samples
     * computed in the variable <code>samples</code> if <code>storingSamples</code> is set to <code>true</code>.
     * This method comes from PropagationTask class.
     *
     * @return a HashMap with an approximated potential computed by the algorithm for each variable.
     * @throws IncompatibleEvidenceException When postResolutionEvidence contradicts preResolutionEvidence, or
     * if all the samples are weighted as 0. It could mean that the evidence case is very specific.
     */
    @Override
    public HashMap<Variable, TablePotential> getPosteriorValues() throws IncompatibleEvidenceException {

        // Begin the time measure
        stopwatch.on();

        EvidenceCase evidence = getPostResolutionEvidence();
        evidence.fuse(getPreResolutionEvidence(), true);

        HashMap<Variable, TablePotential> posteriorValues;
        posteriorValues = new HashMap<>();

        variablesToSample = getVariablesToSample(getVariablesOfInterest(), evidence);

        // Order variables to sample ancestrally
        variablesToSample = ProbNetOperations.sortTopologically(probNet, variablesToSample);


        /// Potential of variables to sample
        ArrayList<Potential> potentialsToSample = new ArrayList<Potential>();


        for (Variable variable : variablesToSample) {
            /// Precondition: getPotentials must return TablePotentials for the sample method to execute properly.
            /// I don't know how.
            potentialsToSample.addAll(probNet.getNode(variable).getPotentials());
        }

        /// Create a table of accumulated probabilities. Initialized to 0.
        double[][] accumulatedProbabilities = new double[variablesOfInterest.size()][];
        for (int indexOfVariable = 0; indexOfVariable < variablesOfInterest.size(); indexOfVariable++) {
            double[] accumulatedProbability = new double[variablesOfInterest.get(indexOfVariable).getNumStates()];
            accumulatedProbabilities[indexOfVariable] = accumulatedProbability;
        }


        Random randomGenerator = new XORShiftRandom();
        accumulatedWeight = 0;
        positiveSampleCount = 0;



        // SAMPLE

        HashMap<Variable, Integer> sampledStateIndexes = new HashMap<>();

        int numberOfVariablesSampled = getVariablesToSample(variablesOfInterest, evidence).size();

        // One extra to store the weight
        double[][] samples = new double[getSampleSize()][numberOfVariablesSampled + 1]; // Here the samples are stored

        for (int i = 0; i < getSampleSize(); i++) {

            // sampleConditioningVariable needs the state of his parents, so if not sampled, set it through:
            setEvidenceInPosteriorValuesIfNotSampled(sampledStateIndexes, evidence);

            int variableNumber = 0;
            for (Potential potential : potentialsToSample) {

                int sample = potential.sampleConditionedVariable(randomGenerator, sampledStateIndexes);
                sampledStateIndexes
                        .put(potential.getVariable(0), sample);


                // If activated, store the sample
                if (isStoringSamples()) {
                    // pause the stopwatch
                    stopwatch.pause();
                    samples[i][variableNumber] = sample;
                    variableNumber++;
                    // restart it
                    stopwatch.on();
                }


            }


            double weight = weight(sampledStateIndexes, evidence);

            // If activated, store the weight
            if (isStoringSamples()) {
                stopwatch.pause();
                samples[i][variableNumber] = weight;
                stopwatch.on();
            }

            // Run through variables of interest.
            for (int j = 0; j < variablesOfInterest.size(); j++) {
                accumulatedProbabilities[j][sampledStateIndexes.get(variablesOfInterest.get(j))] += weight;
            }

            // Take the sample into account
            accumulatedWeight += weight;
            if (weight > 0)
                positiveSampleCount++;
        }

        if (accumulatedWeight == 0) {
            throw new IncompatibleEvidenceException("All samples have been weighted as 0.");
        }

        setSamples(samples); // End of storing of samples
        setAccumulatedWeight(accumulatedWeight);
        setPositiveSampleCount(positiveSampleCount);



        for (int i = 0; i < variablesOfInterest.size(); i++) {
            double[] accumulatedValues = accumulatedProbabilities[i];
                // normalize
                double sum = 0;
                for (int j = 0; j < accumulatedValues.length; j++) {
                    sum += accumulatedValues[j];
                }
                // The for loop is divided because the sum must be completed prior to normalization to be possible
                for (int j = 0; j < accumulatedValues.length; j++) {
                    accumulatedValues[j] = accumulatedValues[j] / sum;
                }

            TablePotential sampledProbabilities = new TablePotential(PotentialRole.JOINT_PROBABILITY,
                    variablesOfInterest.get(i));
            sampledProbabilities.values = accumulatedValues;


            posteriorValues
                    .put(variablesOfInterest.get(i), sampledProbabilities);
        }

        // stop the time measure
        algorithmExecutionTime = stopwatch.off();

        setLastPosteriorValues(posteriorValues);
        return posteriorValues;

    } // End of getPosteriorValues


    // Abstract methods that each child polymorphs

    // If an evidence variable is not sampled, set its value to allow the sampling function (sampleConditionalVariable)
    // to use the values of the evidence.
    protected abstract void setEvidenceInPosteriorValuesIfNotSampled(HashMap<Variable, Integer> sampledStateIndexes,
                                                                     EvidenceCase evidence);

    protected abstract double weight(HashMap<Variable, Integer> sampledStateIndexes, EvidenceCase evidence);

    protected abstract List<Variable> getVariablesToSample(List<Variable> variablesOfInterest, EvidenceCase evidence);



    // Trivial getters and setters go at the end for convention

    public void setSampleSize(int sampleSize) {
        this.sampleSize = sampleSize;
    }
    public int getSampleSize() {
        return sampleSize;
    }

    public double getAlgorithmExecutionTime() {
        return algorithmExecutionTime;
    }

    public List<Variable> getVariablesOfInterest() {
        return variablesOfInterest;
    }
    @Override
    public void setVariablesOfInterest(List<Variable> variablesOfInterest) {
        this.variablesOfInterest = variablesOfInterest;
    }

    public List<Variable> getVariablesToSample() {
        return variablesToSample;
    }


    // Storage getters and setters
    public boolean isStoringSamples() {
        return storingSamples;
    }
    public void setStoringSamples(boolean storingSamples) {
        this.storingSamples = storingSamples;
    }

    public double[][] getSamples() {
        return samples;
    }
    public void setSamples(double[][] samples) {
        this.samples = samples;
    }


    public int getPositiveSampleCount() {
        return positiveSampleCount;
    }
    public void setPositiveSampleCount(int positiveSampleCount) {
        this.positiveSampleCount = positiveSampleCount;
    }

    public double getAccumulatedWeight() {
        return accumulatedWeight;
    }
    public void setAccumulatedWeight(double accumulatedWeight) {
        this.accumulatedWeight = accumulatedWeight;
    }

    /**
     * Returns the ratio of non-null samples versus total samples.
     */
    public double getPositiveSampleRatio() {
        return positiveSampleCount / (double) sampleSize;
    }


    public EvidenceCase getPostResolutionEvidence() {
        return postResolutionEvidence;
    }
    @Override
    public void setPostResolutionEvidence(EvidenceCase postResolutionEvidence) {
        this.postResolutionEvidence = postResolutionEvidence;
    }

    public HashMap<Variable, TablePotential> getLastPosteriorValues() {
        return lastPosteriorValues;
    }

    public void setLastPosteriorValues(HashMap<Variable, TablePotential> lastPosteriorValues) {
        this.lastPosteriorValues = lastPosteriorValues;
    }


}
