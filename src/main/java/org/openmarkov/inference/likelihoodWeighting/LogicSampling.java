/*
 * Copyright (c) CISIAD, UNED, Spain,  2018. Licensed under the GPLv3 licence
 * Unless required by applicable law or agreed to in writing,
 * this code is distributed on an "AS IS" basis,
 * WITHOUT WARRANTIES OF ANY KIND.
 */
package org.openmarkov.inference.likelihoodWeighting;

import org.openmarkov.core.exception.*;
import org.openmarkov.core.inference.annotation.InferenceAnnotation;
import org.openmarkov.core.inference.tasks.Propagation;
import org.openmarkov.core.model.network.EvidenceCase;
import org.openmarkov.core.model.network.ProbNet;
import org.openmarkov.core.model.network.Variable;
import org.openmarkov.core.model.network.modelUncertainty.XORShiftRandom;
import org.openmarkov.core.model.network.potential.Potential;

import java.util.*;

/**
 * Logic Sampling algorithm for bayesian networks.
 *
 * @author ibermejo
 * @author fjdiez
 * @author iagoparis
 * @version 1.0
 */


@InferenceAnnotation(name = "LogicSampling")
public class LogicSampling extends StochasticPropagation implements Propagation {

	public LogicSampling(ProbNet probNet) throws NotEvaluableNetworkException {
		super(probNet);
	}

    /**
     * Creates a random state of the net sampling every node. Then weights this state against the evidence case
     * stored in {@paramref evidence} (In Logic Sampling, matching sampled evidence variable with the findings.)
     * Last, stores in an array sampled states (ordered by variable ancestrally) and the weight and returns it.
     *
     * @param variablesToSample
     * @param evidence the EvidenceCase that holds the findings to apply.
     *
     * @return a double array that includes first the samples of every sampled variable, ordered ancestrally
     * and last the weight of the state of the net resulting from that sample configuration.
     */
    @Override
    protected double[] getSampleValuesAndWeight(List<Variable> variablesToSample, EvidenceCase evidence) {


        HashMap<Variable, Integer> netState = new HashMap<>();

        // Extract potentials to sample
        ArrayList<Potential> potentialsToSample = new ArrayList<>();
        for (Variable variable : variablesToSample) {
            potentialsToSample.addAll(probNet.getNode(variable).getPotentials());
        }

        // and sample them
        Random randomGenerator = new XORShiftRandom();
        double[] sampleAndWeight = new double[variablesToSample.size() + 1];

        int indexOfVariable = 0;
        for (Potential potential : potentialsToSample) {
            int stateSampled = potential.sampleConditionedVariable(randomGenerator, netState);
            netState.put(potential.getVariable(0), stateSampled);
            sampleAndWeight[indexOfVariable] = stateSampled;
            indexOfVariable++;
        }

        // List of findings
        List<Variable> variablesOfEvidence = evidence.getVariables();
        HashMap<Variable, Integer> findings = new HashMap<>();
        for (Variable variable : variablesOfEvidence) {
            findings.put(variable, evidence.getFinding(variable).getStateIndex());
        }

        // Weight matching sampled evidence variable with the findings
        double weight = 1.0;
        for (Variable variable : variablesOfEvidence) {
            if (!netState.get(variable).equals(findings.get(variable))) {
                weight = 0;
            }
        }
        sampleAndWeight[variablesToSample.size() + 1] = weight;

        return sampleAndWeight;
    }

	/**
	 * Variables to sample are that of interest for Logic Sampling algorithm.
	 *
	 * @param variablesOfInterest
	 * @param evidence The findings.
	 * @return the variables that must be sampled.
	 */
	protected List<Variable> getVariablesToSample(List<Variable> variablesOfInterest, EvidenceCase evidence) {
		return variablesOfInterest;
	}

}