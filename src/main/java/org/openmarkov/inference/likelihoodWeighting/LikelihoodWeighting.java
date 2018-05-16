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

	// Constructor
    public LikelihoodWeighting(ProbNet probNet) throws NotEvaluableNetworkException {
        super(probNet);
    }

	@Override
	protected void setEvidenceInPosteriorValuesIfNotSampled(HashMap<Variable, Integer> sampledStateIndexes, EvidenceCase evidence) {
		List<Variable> variablesOfEvidence = evidence.getVariables();

		for (Variable variable : variablesOfEvidence) {
			sampledStateIndexes.put(variable, evidence.getFinding(variable).getStateIndex());
		}
	}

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


/*	*//**
	 * Samples and weights those samples using Likelihood Weighting algorithm (by conditional probabilities of evidence
	 * findings). Storage may be activated for printing purposes.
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


    // posterior probabilities
//        double[][] accumulatedProbabilities = new
//                double[variablesToSample.size()][];
//        // initialize it
//        for (int indexOfVariable = 0; indexOfVariable <
//                variablesToSample.size(); indexOfVariable++) {
//            accumulatedProbabilities[indexOfVariable] =
//                    new
//                            double[variablesToSample.get(indexOfVariable).getNumStates()];
//        }
//        // auxiliary variables for the "for" loop
//        // values samples for the variables, plus the weight of the sample
//        double[] sampledValuesAndWeight = new
//                double[variablesToSample.size()+1];
//        // state obtained for each variable in each sample
//        int stateObtained;
//        // weight of the sample
//        double weight;
//
//        // sample and store the results
//        for (int sampleIndex = 0; sampleIndex < sampleSize;
//             sampleIndex++) {
//            sampledValuesAndWeight = getSampleValuesAndWeight();
//            weight = sampledValuesAndWeight[variablesToSample.size()];
//            accumulatedWeight =+ weight;
//            for (int indexOfVariable = 0; indexOfVariable <
//                    variablesToSample.size(); indexOfVariable++) {
//                stateObtained =
//                        (int)sampledValuesAndWeight[indexOfVariable];
//
//                accumulatedProbabilities[indexOfVariable][stateObtained] =+ weight;
//                if (storeSamples) {
//                    samples[sampleIndex][indexOfVariable] =
//                            sampledValuesAndWeight[indexOfVariable];
//                }
//            }
//        }



	@Override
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

			/// Assign to each evidence variable the state index of its finding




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

		setSamples(samples);
		setAccumulatedWeight(accumulatedWeight);
		setPositiveSampleCount(positiveSampleCount);
		return accumulatedProbabilities;
	}*/



}
