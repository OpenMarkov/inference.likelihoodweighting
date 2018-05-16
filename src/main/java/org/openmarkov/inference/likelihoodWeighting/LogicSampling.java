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

	// Constructor
	public LogicSampling(ProbNet probNet) throws NotEvaluableNetworkException {
		super(probNet);
	}

	@Override
	protected void setEvidenceInPosteriorValuesIfNotSampled(HashMap<Variable, Integer> sampledStateIndexes, EvidenceCase evidence) {
		// As evidence variables are sampled. This method should do nothing.
	}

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

/*
	*//**
	 * Samples and weights those samples using Logic Sampling algorithm (matching sampled evidence variable with
	 * the findings). Storage may be activated for printing purposes.
	 *
	 * @param variablesOfInterest The variables that the algorithm takes into account (usually means everyone).
	 * @param evidence The findings.
	 * @param potentialsToSample The potentials of the variables that will be sampled.
	 * @param isStoringSamples If the samples should be stored or not (for printing purposes).
	 * @return The sampled probabilities computed for every variable
	 *
	 * @throws IncompatibleEvidenceException if all the samples are weighted as 0. It could mean that the evidence case
	 * is very specific.
	 *
	 * If samples are stored, they will be in the variable samples of the parent class
	 * StochasticPropagation
	 *//*
	protected ArrayList<double[]> sampleAndWeigh(List<Variable> variablesOfInterest, EvidenceCase evidence,
												 List<Potential> potentialsToSample)
										throws IncompatibleEvidenceException {

		/// Create a table of accumulated probabilities. Initialized to 0.
		ArrayList<double[]> accumulatedProbabilities = new ArrayList<>(variablesOfInterest.size());
		for (Variable variable : variablesOfInterest) {
			double[] accumulatedProbability = new double[variable.getNumStates()];
			accumulatedProbabilities.add(accumulatedProbability);
		}


		Random randomGenerator = new XORShiftRandom();
		accumulatedWeight = 0;
		positiveSampleCount = 0;



		// SAMPLE
		List<Variable> variablesOfEvidence = evidence.getVariables();

		HashMap<Variable, Integer> sampledStateIndexes = new HashMap<Variable, Integer>();



		int numberOfVariablesSampled = getVariablesToSample(variablesOfInterest, evidence).size();

		// One extra to store the weight
		double[][] samples = new double[getSampleSize()][numberOfVariablesSampled + 1]; // Here the samples are stored

		for (int i = 0; i < getSampleSize(); i++) {


			int variableNumber = 0; // Counter of variable position
			for (Potential potential : potentialsToSample) { // Iteration without index to avoid conversion of List to ArrayList

				int sample = potential.sampleConditionedVariable(randomGenerator, sampledStateIndexes);
				sampledStateIndexes
						.put(potential.getVariable(0), sample);

				// If activated, store the sample
				if (isStoringSamples()) {
					// pause the stopwatch
					super.stopwatch.pause();
					samples[i][variableNumber] = sample;
					variableNumber++;
					// restart it
					super.stopwatch.on();
				}

			}

			// WEIGHTING



			// If activated, store the weight
			if (isStoringSamples()) {
				super.stopwatch.pause();
				samples[i][variableNumber] = weight;
				super.stopwatch.on();
			}

			// Run through variables of interest.
			for (int j = 0; j < variablesOfInterest.size(); j++) {
					accumulatedProbabilities.get(j)[sampledStateIndexes.get(variablesOfInterest.get(j))] += weight;
			}

			// Take the sample into account
			accumulatedWeight += weight;
			if (weight > 0)
				positiveSampleCount++;

		}


		if (accumulatedWeight == 0) {
			throw new IncompatibleEvidenceException("All samples have been weighted as 0.");
		}

		// TODO AVOID THIS MIXED OUTPUT
		setSamples(samples); // TODO Maybe using super. directly is better to avoid getter/setter
		setAccumulatedWeight(accumulatedWeight);
		setPositiveSampleCount(positiveSampleCount);
		return accumulatedProbabilities;
	}*/



}
