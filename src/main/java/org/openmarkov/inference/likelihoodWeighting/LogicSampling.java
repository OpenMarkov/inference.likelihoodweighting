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
	 * In the sampled states table, if evidence variable has not been sampled, this method sets the findings instead.
	 * Since Logic Sampling samples evidence variable, this polymorph does <b>nothing</b>.
	 */
	@Override
	protected void setEvidenceInPosteriorValuesIfNotSampled(HashMap<Variable, Integer> sampledStateIndexes,
															EvidenceCase evidence) {
	}

	/**
	 * Weights the sampling case defined by {@paramref sampledStateIndexes} with the evidence {@paramref evidence}.
	 * That is, in Logic Sampling, matching sampled evidence variable with the findings.
	 *
	 * @param sampledStateIndexes a list with a sampled state for each variable (stored as an index).
	 * @param evidence the EvidenceCase that holds the findings to apply.
	 * @return the (1-0) weight.
	 */
	@Override
	protected double weight(HashMap<Variable, Integer> sampledStateIndexes, EvidenceCase evidence){
		List<Variable> variablesOfEvidence = evidence.getVariables();

		// Logic sampling specific
		HashMap<Variable, Integer> findings = new HashMap<Variable, Integer>();

		/// Assign to each evidence variable the state index of its finding
		for (Variable variable : variablesOfEvidence) {
			findings.put(variable, evidence.getFinding(variable).getStateIndex());
		}

		// Weight sampling according to Logic Sampling
		double weight = 1.0;
		for (Variable variable : variablesOfEvidence) {
			if (!sampledStateIndexes.get(variable).equals(findings.get(variable))) {
				weight = 0;
			}
		}
		return weight;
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
