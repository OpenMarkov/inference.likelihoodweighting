/*
 * Copyright (c) CISIAD, UNED, Spain,  2018. Licensed under the GPLv3 licence
 * Unless required by applicable law or agreed to in writing,
 * this code is distributed on an "AS IS" basis,
 * WITHOUT WARRANTIES OF ANY KIND.
 */
package org.openmarkov.inference.likelihoodWeighting;

import org.openmarkov.core.exception.*;
import org.openmarkov.core.inference.InferenceAlgorithm;
import org.openmarkov.core.inference.annotation.InferenceAnnotation;
import org.openmarkov.core.inference.tasks.Propagation;
import org.openmarkov.core.model.graph.Link;
import org.openmarkov.core.model.network.*;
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
 * Logic Sampling algorithm for bayesian networks.
 *
 * @author ibermejo
 * @author fjdiez
 * @author iagoparis
 * @version 1.0
 */


@InferenceAnnotation(name = "LogicSampling")
public class LogicSampling extends StochasticPropagationAlgorithm implements Propagation {


	private double accumulatedWeight;
	private int positiveSampleCount;

	// Constructor
	public LogicSampling(ProbNet probNet) throws NotEvaluableNetworkException {
		super(probNet);
		this.name = "LogicSampling";
		setPostResolutionEvidence(new EvidenceCase());
	}

	// Samples and weight those samples as Logic Sampling (zeroing when sampled evidence variable is not finding)
	// Storage may be activated for printing purposes.
	protected ArrayList<double[]> sampleAndWeigh(List<Variable> variablesOfInterest, EvidenceCase evidence,
											     List<Potential> potentialsToSample, List<Potential> linkRestrictions,
												 boolean storeSamples)
											throws IncompatibleEvidenceException {

		/// Create a table of accumulated probabilities. Initialized to 0.
		ArrayList<double[]> accumulatedProbabilities = new ArrayList<>(variablesOfInterest.size());
		for (Variable variable : variablesOfInterest) {
			/// Continuous variables have only one state.
			double[] accumulatedProbability = new double[variable.getNumStates()];
			accumulatedProbabilities.add(accumulatedProbability);
		}


		Random randomGenerator = new XORShiftRandom();
		accumulatedWeight = 0;
		positiveSampleCount = 0;


		HashMap<Variable, Double> utilities = new HashMap<>();


		// SAMPLE
		List<Variable> variablesOfEvidence = evidence.getVariables();

		HashMap<Variable, Integer> sampledStateIndexes = new HashMap<Variable, Integer>();

		HashMap<Variable, Integer> findings = new HashMap<Variable, Integer>();

		/// Assign to each evidence variable the state index of its finding
		for (Variable variable : variablesOfEvidence) {
			findings.put(variable, evidence.getFinding(variable).getStateIndex());
			/// sampledStateIndexes.put(variable, evidence.getFinding(variable).getNumericalValue());
			/// Requires double (instead of int) HashMap

		}

		int numberOfVariablesSampled = getVariablesToSample(variablesOfInterest, evidence).size();

		// One extra to store the weight
		double[][] sampleStorage = new double[getSampleSize()][numberOfVariablesSampled + 1]; // Sample storage

		for (int i = 0; i < getSampleSize(); i++) {

			int variableNumber = 0; // Counter of variable position in
			for (Potential potential : potentialsToSample) { // Iteration without index to avoid conversion
				// of List to ArrayList

				int sample = potential.sampleConditionedVariable(randomGenerator, sampledStateIndexes);
				sampledStateIndexes
						.put(potential.getVariable(0), sample);

				// If activated, store the sample
				if (storeSamples) {
					// pause the stopwatch
					super.stopwatch.pause();
					sampleStorage[i][variableNumber] = sample;
					variableNumber++;
					// restart it
					super.stopwatch.on();
				}

			}




			/// Made with utility nodes in mind. Not implemented yet.
			/*
			for (Potential potential : potentialsToSample) {
				/// If the potential is not of utility
				if (potential.getPotentialRole() != PotentialRole.UTILITY) {
					/// Create an entry (variable, sampleOfIt)
					sampledStateIndexes
							.put(potential.getVariable(0), potential.sampleConditionedVariable(randomGenerator, sampledStateIndexes));
				} else {
					/// fill utilities with (utility variable, utility value)
					utilities.put(potential.getUtilityVariable(), potential.getUtility(sampledStateIndexes, utilities));
				}
			}
			*/


			// WEIGHTING

			// Weight sampling according to Logic Sampling
			double weight = 1.0;
			for (Variable variable : variablesOfEvidence) {
				if (!sampledStateIndexes.get(variable).equals(findings.get(variable))) {
					weight = 0;
				}
			}
			// Apply link restrictions to the weight
			for (Potential potential : linkRestrictions) {
				weight *= potential.getProbability(sampledStateIndexes);
			}

			// If activated, store the weight
			if (storeSamples) {
				super.stopwatch.pause();
				sampleStorage[i][variableNumber] = weight;
				super.stopwatch.on();
			}

			// Run through variables of interest.
			for (int j = 0; j < variablesOfInterest.size(); j++) {
				// Maybe a cases would be nice. If variable of interest non-utility
				if (accumulatedProbabilities.get(j).length > 1) {
					// Add weight to the state obtained in this sample
					accumulatedProbabilities.get(j)[sampledStateIndexes.get(variablesOfInterest.get(j))] += weight;
				} else {
					// Add the utility times the weight
					accumulatedProbabilities.get(j)[0] += utilities.get(variablesOfInterest.get(j)) * weight;
				}
			}

			// Take the sample into account
			accumulatedWeight += weight;
			if (weight > 0)
				positiveSampleCount++;

		}


		if (accumulatedWeight == 0) {
			throw new IncompatibleEvidenceException("All samples have been weighted as 0.");
		}


		setSampleStorage(sampleStorage); // TODO Maybe using super. directly is better to avoid getter/setter
		setAccumulatedWeight(accumulatedWeight);
		setPositiveSampleCount(positiveSampleCount);
		return accumulatedProbabilities;
	}

	// Variables to sample are that of interest for Logic Sampling algorithm
    protected List<Variable> getVariablesToSample(List<Variable> variablesOfInterest, EvidenceCase evidence) {
        return variablesOfInterest;
    }

}
