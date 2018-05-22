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
 * Likelihood Weighting algorithm for bayesian networks.
 *
 * @author ibermejo
 * @author fjdiez
 * @author iagoparis
 * @version 1.1
 */


@InferenceAnnotation(name = "LikelihoodWeighting")
public class LikelihoodWeighting extends StochasticPropagation implements Propagation {

    public LikelihoodWeighting(ProbNet probNet) throws NotEvaluableNetworkException {
        super(probNet);
    }

	/**
	 * Creates a random state of the net setting findings in its nodes and sampling the others. Then weights this
	 * state against the evidence case stored in {@paramref evidence} (In Likelihood Weighting, this means
	 * by conditional probabilities of evidence findings). Last, this method stores in an array the net state
	 * (ordered by variable ancestrally) and the weight and returns it.
	 *
	 * @param variablesOfInterest
	 * @param evidence the EvidenceCase that holds the findings to apply.
	 *
	 * @return a double array that includes first the samples of every sampled variable, ordered ancestrally
	 * and last the weight of the state of the net resulting from that sample configuration.
	 */
	@Override
	protected double[] getNetStateAndWeight(List<Variable> variablesOfInterest, EvidenceCase evidence) {

        HashMap<Variable, Integer> netState = new HashMap<>();
        Random randomGenerator = new XORShiftRandom();
        double[] netStateAndWeight = new double[variablesOfInterest.size() + 1];

        for (int indexOfVariable = 0; indexOfVariable < variablesOfInterest.size(); indexOfVariable++) {
            Variable variable = variablesOfInterest.get(indexOfVariable);
            if (evidence.contains(variable)) {
                int finding = evidence.getFinding(variable).getStateIndex();
                netState.put(variable, finding);
                netStateAndWeight[indexOfVariable] = finding;

            } else {
                // Extract potential
                Potential potential = probNet.getNode(variablesOfInterest.get(indexOfVariable)).getPotentials().get(0);

                // Sample
                int stateSampled = potential.sampleConditionedVariable(randomGenerator, netState);
                netState.put(variable, stateSampled);
                netStateAndWeight[indexOfVariable] = stateSampled;
            }
        }

		/// Extract potentials to compute weight
		List<Potential> potentialsOfEvidence = new ArrayList<>();
        List<Variable> variablesOfEvidence = evidence.getVariables();

		for (Variable variable : variablesOfEvidence) {
			try {
				potentialsOfEvidence.addAll(probNet.getNode(variable).getPotentials());
			} catch (NullPointerException e) {
				throw new NullPointerException("Variable " + variable.getName() + " has no Potential");
			}
		}

		// Weight by conditional probabilities of evidence findings
		double weight = 1.0;
		for (Potential potential : potentialsOfEvidence) {
			// [Íñigo] Ignore potentials that belong to parentless nodes as they are constant across samples

			// Don't enter if parentless evidence node with P(sample) != 0. It is rebasing the maximum weight to 1
			// in the case of a common factor reducing every sample (parentless evidence node case).
			if (potential.getVariables().size() > 1 || potential.getProbability(netState) == 0) {
				weight *= potential.getProbability(netState);
			}
		}
        netStateAndWeight[variablesOfInterest.size()] = weight;

		return netStateAndWeight;
	}

	/**
	 * Variables to sample are that of interest except evidence ones for Likelihood Weighting algorithm.
	 *
	 * @param variablesOfInterest
	 * @param evidence The findings.
	 * @return the variables that must be sampled.
	 */
	@Override
	protected List<Variable> getVariablesToSample(List<Variable> variablesOfInterest, EvidenceCase evidence) {
		List<Variable> variablesToSample = new ArrayList<Variable>();

		for (Variable variable : variablesOfInterest) {
			if (!evidence.contains(variable)) {
				variablesToSample.add(variable);
			}
		}

		return variablesToSample;
	}

}
