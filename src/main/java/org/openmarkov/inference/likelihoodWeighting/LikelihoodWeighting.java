
package org.openmarkov.inference.likelihoodWeighting;

/*
 * Copyright 2011 CISIAD, UNED, Spain Licensed under the European Union Public
 * Licence, version 1.1 (EUPL) Unless required by applicable law, this code is
 * distributed on an "AS IS" basis, WITHOUT WARRANTIES OF ANY KIND.
 */
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Hashtable;
import java.util.Random;
import java.util.Stack;

import org.openmarkov.core.exception.CanNotDoEditException;
import org.openmarkov.core.exception.ConstraintViolationException;
import org.openmarkov.core.exception.DoEditException;
import org.openmarkov.core.exception.NonProjectablePotentialException;
import org.openmarkov.core.exception.NormalizeNullVectorException;
import org.openmarkov.core.exception.NotEnoughMemoryException;
import org.openmarkov.core.exception.NotEvaluableNetworkException;
import org.openmarkov.core.exception.ProbNodeNotFoundException;
import org.openmarkov.core.exception.WrongCriterionException;
import org.openmarkov.core.exception.WrongGraphStructureException;
import org.openmarkov.core.inference.IncompatibleEvidenceException;
import org.openmarkov.core.inference.InferenceAlgorithm;
import org.openmarkov.core.inference.StrategyUtilities;
import org.openmarkov.core.inference.annotation.InferenceAnnotation;
import org.openmarkov.core.model.graph.Graph;
import org.openmarkov.core.model.graph.Node;
import org.openmarkov.core.model.network.NodeType;
import org.openmarkov.core.model.network.ProbNet;
import org.openmarkov.core.model.network.ProbNode;
import org.openmarkov.core.model.network.Variable;
import org.openmarkov.core.model.network.constraint.OnlyChanceNodes;
import org.openmarkov.core.model.network.potential.Potential;
import org.openmarkov.core.model.network.potential.PotentialRole;
import org.openmarkov.core.model.network.potential.TablePotential;
import org.openmarkov.core.model.network.potential.operation.DiscretePotentialOperations;

/**
 * Likelihood weighting algorithm for bayesian networks.
 * @author ibermejo
 * @author fjdiez
 * @version 1.0
 */
@InferenceAnnotation(name = "LikelihoodWeighting")
public class LikelihoodWeighting extends InferenceAlgorithm
{
    private static final int SAMPLE_SIZE = 10000;
    
    public LikelihoodWeighting (ProbNet probNet)
        throws NotEvaluableNetworkException
    {
        super (probNet);
    }

    @Override
    public boolean isEvaluable (ProbNet probNet)
    {
        return true;
    }

    @Override
    public HashMap<Variable, Potential> getIndividualProbabilities (ArrayList<Variable> variablesOfInterest)
        throws NotEnoughMemoryException,
        NormalizeNullVectorException,
        DoEditException,
        ConstraintViolationException,
        CanNotDoEditException,
        NotEvaluableNetworkException,
        NonProjectablePotentialException,
        WrongCriterionException,
        WrongGraphStructureException,
        ProbNodeNotFoundException,
        IncompatibleEvidenceException
    {
        HashMap<Variable, Potential> individualProbabilities;
        individualProbabilities = new HashMap<Variable, Potential> ();
        // List of variables to sample
        ArrayList<Variable> variablesToSample = new ArrayList<Variable>();
        for(Variable variable:  variablesOfInterest)
        {
            if(!evidence.contains (variable))
            {
                variablesToSample.add (variable);
            }
        }
        // Order variables to sample ancestrally
        variablesToSample = sortTopologically(probNet, variablesToSample);
        
        ArrayList<Potential> potentialsToSample = new ArrayList<Potential> ();
        for(Variable variable: variablesToSample)
        {
            potentialsToSample.addAll (probNet.getProbNode (variable).getPotentials ());
        }
        // List of Variables of Evidence
        ArrayList<Variable> variablesOfEvidence = evidence.getVariables ();
        ArrayList<Potential> potentialsOfEvidence = new ArrayList<Potential> ();
        for(Variable variable: variablesOfEvidence)
        {
        	try
        	{
        		potentialsOfEvidence.add (probNet.getProbNode (variable).getPotentials ().get (0));
        	}catch(NullPointerException e)
        	{
        		throw new NullPointerException("Variable " + variable.getName() + "has no Potential");
        	}
        }

        ArrayList<int[]> parentIndexes = new ArrayList<int[]> ();
        for(Potential potential: potentialsOfEvidence)
        {
            int[] indexes = new int[potential.getVariables ().size ()-1];
            for(int j=1; j< potential.getVariables ().size(); ++j)
            {
                indexes[j-1] = variablesToSample.indexOf (potential.getVariable (j));
            }
            parentIndexes.add (indexes);
        }      
        
        HashMap<Variable, Integer> sampledStateIndexes = new HashMap<Variable, Integer> ();
        for(Variable variable:  evidence.getVariables ())
        {
            sampledStateIndexes.put (variable, evidence.getFinding (variable).getStateIndex ());
        }
        
        ArrayList<double[]> accumulatedProbabilities = new ArrayList<double[]> (variablesOfInterest.size ());
        for(Variable variable:  variablesOfInterest)
        {
            double[] accumulatedProbability = new double[variable.getNumStates ()];
            for(int i= 0; i < accumulatedProbability.length; ++i)
            {
                accumulatedProbability[i]=0.0;
            }
            if(evidence.contains (variable))
            {
                accumulatedProbability[evidence.getState (variable)] = 1.0;
            }
            accumulatedProbabilities.add (accumulatedProbability);
        }        

        // Loop through sampling until we reach sample limit
        Random randomGenerator = new Random ();
        for (int i = 0; i < SAMPLE_SIZE; ++i)
        {
            // Sample
            for(Potential potential: potentialsToSample)
            {
                sampledStateIndexes.put (potential.getVariable (0),
                                         potential.sample (randomGenerator, sampledStateIndexes));
            }
            // Weight
            double weight = 1.0;
            for(Potential potential: potentialsOfEvidence)
            {
                weight*= potential.getProbability (sampledStateIndexes);
            }
            for(int j = 0; j < variablesOfInterest.size (); j++)
            {
                accumulatedProbabilities.get (j)[sampledStateIndexes.get(variablesOfInterest.get (j))] += weight;
            }
            
        }
        try
        {
	        // Normalize
	        for (int i=0; i < variablesOfInterest.size (); ++i){
	            TablePotential jointProbability = new TablePotential (PotentialRole.JOINT_PROBABILITY,
	                                                                  variablesOfInterest.get (i));
	            jointProbability.values = accumulatedProbabilities.get (i);
	            individualProbabilities.put (variablesOfInterest.get (i),
	                                         DiscretePotentialOperations.normalize (jointProbability));
	        }
        }catch(NormalizeNullVectorException e)
        {
        	throw new IncompatibleEvidenceException();
        }
        return individualProbabilities;
    }

    @Override
    public HashMap<Variable, Potential> getIndividualProbabilities ()
        throws NotEnoughMemoryException,
        NormalizeNullVectorException,
        DoEditException,
        ConstraintViolationException,
        CanNotDoEditException,
        NotEvaluableNetworkException,
        NonProjectablePotentialException,
        WrongCriterionException,
        WrongGraphStructureException,
        ProbNodeNotFoundException,
        IncompatibleEvidenceException
    {
        ArrayList<Variable> variablesOfInterest = probNet.getChanceAndDecisionVariables ();
        return getIndividualProbabilities(variablesOfInterest);
    }

    public Hashtable<Variable, Double> getExpectedUtilities ()
            throws NotEnoughMemoryException,
            WrongGraphStructureException,
            ConstraintViolationException,
            CanNotDoEditException,
            DoEditException,
            NonProjectablePotentialException,
            WrongCriterionException,
            NotEvaluableNetworkException,
            ProbNodeNotFoundException,
            IncompatibleEvidenceException,
            NormalizeNullVectorException
        {
    	HashMap<Variable, Potential> individualProbabilities = null;
    	try {
			individualProbabilities = getIndividualProbabilities ();
		} catch (Exception e) {
			e.printStackTrace();
		}
    	Hashtable<Variable, Double> expectedUtilities = new Hashtable<Variable, Double>(); 
    	ArrayList<Variable> utilityVariables = probNet.getVariables(NodeType.UTILITY);
    	for(Variable utilityVariable: utilityVariables)
    	{
    		Potential utilityPotential = probNet.getPotentials(utilityVariable).get(0);
    		ArrayList<Potential> potentials = new ArrayList<Potential>();
    		potentials.add(utilityPotential);
    		for(Variable variable: utilityPotential.getVariables())
    		{
    			potentials.add(individualProbabilities.get(variable));
    		}
    		ArrayList<Variable> variablesToEliminate = new ArrayList<Variable>(utilityPotential.getVariables());
    		variablesToEliminate.add(utilityVariable);
    		TablePotential potential = DiscretePotentialOperations.multiplyAndMarginalize(potentials, new ArrayList<Variable>(), variablesToEliminate);
    		expectedUtilities.put(utilityVariable, potential.values[0]);
    	}
    	return expectedUtilities;        }
    

    /**
     * Uses the algorithm by Kahn (1962)
     * @param probNet
     * @param variablesToSort
     */
    public ArrayList<Variable> sortTopologically (ProbNet probNet, ArrayList<Variable> variablesToSort)
    {
        Graph graph = probNet.getGraph().copy ();
        ArrayList<Variable> sortedVariables = new ArrayList<Variable> (variablesToSort.size ());
        // Empty list that will contain the sorted elements
        Stack<Node> s = new Stack<Node> ();
        // Set of all nodes with no incoming edges
        ArrayList<Node> l = new ArrayList<Node> ();
        // Look for variables/nodes with no parents
        for(Node node: graph.getNodes ())
        {
            if(node.getParents ().size () == 0)
            {
                s.push (node);
            }
        }
        // while S is non-empty do
        while(!s.isEmpty ())
        {
            // remove a node n from S
            Node n = s.pop ();
            // insert n into L
            l.add (n);
            // for each node m with an edge e from n to m do
            for(Node m: n.getChildren ())
            {
                //remove edge e from the graph
                graph.removeLink (n, m, true);
                //if m has no other incoming edges then insert m into S
                if(m.getParents ().isEmpty ())
                {
                    s.push (m);
                }
            }
        }
        // fill sortedVariables list with filtering the l list with the list of variables to sort
        for(Node node: l)
        {
            if(variablesToSort.contains (((ProbNode)node.getObject ()).getVariable ()))
            {
                sortedVariables.add (((ProbNode)node.getObject ()).getVariable ());
            }
        }        
        return sortedVariables;
    }

	@Override
	public StrategyUtilities getUtilityTables()
			throws NotEnoughMemoryException, WrongGraphStructureException,
			ConstraintViolationException, CanNotDoEditException,
			DoEditException, NonProjectablePotentialException,
			WrongCriterionException, ProbNodeNotFoundException {
		// TODO Auto-generated method stub
		return null;
	}    
}
