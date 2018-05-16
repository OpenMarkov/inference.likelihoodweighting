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
	 *  In the sampled states list, if evidence variable has not been sampled, this method sets the findings instead.
	 *  This satisfy the method (sampleConditionalVariable) when it asks about parent nodes values (and the node
	 *  happen to be evidence).
	 * @param sampledStateIndexes a list with a sampled state for each variable (stored as an index).
	 * @param evidence the EvidenceCase that holds the findings to apply.
	 */
	@Override
	protected void setEvidenceInPosteriorValuesIfNotSampled(HashMap<Variable, Integer> sampledStateIndexes, EvidenceCase evidence) {
		List<Variable> variablesOfEvidence = evidence.getVariables();

		for (Variable variable : variablesOfEvidence) {
			sampledStateIndexes.put(variable, evidence.getFinding(variable).getStateIndex());
		}
	}

	/**
	 * Weights the sampling case defined by {@paramref sampledStateIndexes} with the evidence {@paramref evidence}.
	 * That is, in Likelihood Weighting, by conditional probabilities of evidence findings.
	 *
	 * @param sampledStateIndexes a list with a sampled state for each variable (stored as an index).
	 * @param evidence the EvidenceCase that holds the findings to apply.
	 * @return the (1-0) weight.
	 */
	@Override
	protected double weight(HashMap<Variable, Integer> sampledStateIndexes, EvidenceCase evidence){
		/// LikelihoodWeighting-specific: extract potentials to compute weight later
		List<Variable> variablesOfEvidence = evidence.getVariables();
		List<Potential> potentialsOfEvidence = new ArrayList<>();

		for (Variable variable : variablesOfEvidence) {
			try {
				List<Potential> potentials;
				potentialsOfEvidence.addAll(probNet.getNode(variable).getPotentials());
			} catch (NullPointerException e) {
				throw new NullPointerException("Variable " + variable.getName() + " has no Potential");
			}
		}



		// Weight sampling according to Likelihood Weighting
		double weight = 1.0;
		for (Potential potential : potentialsOfEvidence) {
			// [Íñigo] Ignore potentials that belong to parentless nodes as they are constant across samples
			// I don't understand why test for getProbability == 0
			// If it is not a parentless node or it is impossible that sample occurs (Logical weighting?)
			// Don't enter if parentless evidence node with P(sample) != 0
			if (potential.getVariables().size() > 1 || potential.getProbability(sampledStateIndexes) == 0) {
				weight *= potential.getProbability(sampledStateIndexes);
			}
		}
    	return weight;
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
