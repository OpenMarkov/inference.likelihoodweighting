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
import org.openmarkov.core.model.network.EvidenceCase;
import org.openmarkov.core.model.network.ProbNet;
import org.openmarkov.core.model.network.ProbNetOperations;
import org.openmarkov.core.model.network.Variable;
import org.openmarkov.core.model.network.constraint.PNConstraint;
import org.openmarkov.core.model.network.potential.PotentialRole;
import org.openmarkov.core.model.network.potential.TablePotential;
import org.openmarkov.core.model.network.type.BayesianNetworkType;
import org.openmarkov.core.model.network.type.NetworkType;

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

    private EvidenceCase postResolutionEvidence;
    private List<Variable> variablesOfInterest;


    private List<Variable> variablesToSample;

    // whether the algorithm stores the samples
    private boolean storingSamples;
    // samples (if they are stored)
    private double[][] samples;

    // sum of the weights of the samples
    private double accumulatedWeight;
    // number of samples with a non-null weight
    private int numPositiveSamples;

    private double algorithmExecutionTime;
    // Last output of getPosteriorValues(). Saves running the propagation every time needed. Created to avoid running
    // the propagation inside writeToXlsx method in the StochasticPropagationOutput plugin.
    private HashMap<Variable,TablePotential> lastPosteriorValues;

    public StochasticPropagation(ProbNet probNet) throws NotEvaluableNetworkException {
        super(probNet);
        this.variablesOfInterest = probNet.getVariables();
        this.sampleSize = DEFAULT_SAMPLE_SIZE;
        this.postResolutionEvidence = new EvidenceCase();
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
     * Propagates the evidence through the net using a stochastic propagation algorithm.
     * It returns the posterior values and, if <code>storingSamples</code> is true,
     * stores the samples in the variable <code>samples</code> .
     *
     * @return the approximate posterior value(s) for each variable of interest.
     * @throws IncompatibleEvidenceException When postResolutionEvidence contradicts preResolutionEvidence, or
     * if all the samples are weighted as 0. It could mean that the evidence case is very specific.
     */
    @Override
    public HashMap<Variable, TablePotential> getPosteriorValues() throws IncompatibleEvidenceException {

        long startTime = System.nanoTime();

        EvidenceCase evidence = getPostResolutionEvidence();
        evidence.fuse(getPreResolutionEvidence(), true);


        // Order variables ancestrally
        List<Variable> sortedVariablesOfInterest = ProbNetOperations.sortTopologically(probNet, variablesOfInterest);
        int numOfVariables = sortedVariablesOfInterest.size();

        /// Create a table of accumulated probabilities. Initialize it.
        double[][] accumulatedProbabilities = new double[numOfVariables][];
        for (int indexOfVariable = 0; indexOfVariable < numOfVariables; indexOfVariable++) {
            double[] accumulatedProbability = new double[sortedVariablesOfInterest.get(indexOfVariable).getNumStates()];
            accumulatedProbabilities[indexOfVariable] = accumulatedProbability;
        }

        variablesToSample = getVariablesToSample(variablesOfInterest, evidence);
        int numOfVariablesToSample = variablesToSample.size();
        // One extra to store the weight
        double[][] samples = new double[getSampleSize()][numOfVariablesToSample + 1];

        HashMap<Variable, TablePotential> posteriorValues = new HashMap<>();

        accumulatedWeight = 0;
        numPositiveSamples = 0;

        // auxiliary variables for the "for" loop
        // values sampled, plus the weight of the sample
        double[] netState;
        // weight of the sample
        double weight;

        // sample and store the results
        for (int sampleIndex = 0; sampleIndex < sampleSize; sampleIndex++) {
            // for each sample...
            netState = getNetStateAndWeight(sortedVariablesOfInterest, evidence);
            weight = netState[netState.length - 1];
            accumulatedWeight += weight;
            if (weight > 0) {
                numPositiveSamples++;
            }

            int stateObtained;
            int indexOfStoredVariable = 0;
            for (int indexOfVariable = 0; indexOfVariable < numOfVariables; indexOfVariable++) {
                // for each variable...
                stateObtained = (int) netState[indexOfVariable];
                accumulatedProbabilities[indexOfVariable][stateObtained] += weight;
                if (storingSamples) {
                    // If variable was sampled (because evidence variables in Likelihood Weighting are not)
                    if (variablesToSample.indexOf(sortedVariablesOfInterest.get(indexOfVariable)) > 0) {
                        samples[sampleIndex][indexOfStoredVariable] = netState[indexOfVariable];
                        indexOfStoredVariable++;
                    }
                }
            }
            if (storingSamples) {
                samples[sampleIndex][samples[sampleIndex].length - 1] = weight;
            }
        }


        if (accumulatedWeight == 0) {
            throw new IncompatibleEvidenceException("All samples have been weighted as 0.");
        }

        setSamples(samples); // End of storing of samples
        setAccumulatedWeight(accumulatedWeight);
        setNumPositiveSamples(numPositiveSamples);

        // normalize the posterior probabilities
        for (int i = 0; i < numOfVariables; i++) {
            double[] accumulatedValues = accumulatedProbabilities[i];
                // normalize
                double sum = 0;
                for (int j = 0; j < accumulatedValues.length; j++) {
                    sum += accumulatedValues[j];
                }

                // The for loop is divided because the sum must be completed prior to normalization to be possible
                for (int j = 0; j < accumulatedValues.length; j++) {
                    if (sum > 0) {
                        accumulatedValues[j] = accumulatedValues[j] / sum;
                    } // if sum = 0, every accumulated value is 0 and no normalization is needed.
                }

            TablePotential sampledProbabilities = new TablePotential(PotentialRole.JOINT_PROBABILITY,
                    sortedVariablesOfInterest.get(i));
            sampledProbabilities.values = accumulatedValues;
            posteriorValues.put(sortedVariablesOfInterest.get(i), sampledProbabilities);
        }


        // stop the time measure
        long endTime = System.nanoTime();
        algorithmExecutionTime = ((double) (endTime - startTime))/1000000; // Turn to milliseconds

        setLastPosteriorValues(posteriorValues);
        return posteriorValues;

    } // End of getPosteriorValues


    protected abstract double[] getNetStateAndWeight(List<Variable> variablesOfInterest, EvidenceCase evidence);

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


    public int getNumPositiveSamples() {
        return numPositiveSamples;
    }
    public void setNumPositiveSamples(int numPositiveSamples) {
        this.numPositiveSamples = numPositiveSamples;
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
        return numPositiveSamples / (double) sampleSize;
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
