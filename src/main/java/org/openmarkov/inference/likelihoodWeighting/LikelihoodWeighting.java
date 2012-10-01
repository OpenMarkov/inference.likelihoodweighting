/*
 * Copyright 2011 CISIAD, UNED, Spain Licensed under the European Union Public
 * Licence, version 1.1 (EUPL) Unless required by applicable law, this code is
 * distributed on an "AS IS" basis, WITHOUT WARRANTIES OF ANY KIND.
 */
package org.openmarkov.inference.likelihoodWeighting;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Random;
import java.util.Stack;

import org.openmarkov.core.exception.IncompatibleEvidenceException;
import org.openmarkov.core.exception.InvalidStateException;
import org.openmarkov.core.exception.NormalizeNullVectorException;
import org.openmarkov.core.exception.NotEnoughMemoryException;
import org.openmarkov.core.exception.NotEvaluableNetworkException;
import org.openmarkov.core.inference.InferenceAlgorithm;
import org.openmarkov.core.inference.annotation.InferenceAnnotation;
import org.openmarkov.core.model.graph.Graph;
import org.openmarkov.core.model.graph.Link;
import org.openmarkov.core.model.graph.Node;
import org.openmarkov.core.model.network.EvidenceCase;
import org.openmarkov.core.model.network.Finding;
import org.openmarkov.core.model.network.NodeType;
import org.openmarkov.core.model.network.ProbNet;
import org.openmarkov.core.model.network.ProbNode;
import org.openmarkov.core.model.network.Variable;
import org.openmarkov.core.model.network.potential.Potential;
import org.openmarkov.core.model.network.potential.PotentialRole;
import org.openmarkov.core.model.network.potential.TablePotential;
import org.openmarkov.core.model.network.potential.operation.DiscretePotentialOperations;
import org.openmarkov.core.model.network.type.BayesianNetworkType;
import org.openmarkov.core.model.network.type.TuningNetworkType;

/**
 * Likelihood weighting algorithm for bayesian networks.
 * @author ibermejo
 * @author fjdiez
 * @version 1.0
 */
@InferenceAnnotation(name = "LikelihoodWeighting")
public class LikelihoodWeighting extends InferenceAlgorithm
{
    private static final int DEFAULT_SAMPLE_SIZE = 10000;
    
    private int sampleSize = DEFAULT_SAMPLE_SIZE;
    
    public LikelihoodWeighting (ProbNet probNet)
        throws NotEvaluableNetworkException
    {
        super (probNet);
    }

    @Override
    public boolean isEvaluable (ProbNet probNet)
    {
        return (probNet.getNetworkType ().equals (BayesianNetworkType.getUniqueInstance ()) || 
                probNet.getNetworkType ().equals (TuningNetworkType.getUniqueInstance ()));
    }

    @Override
    public HashMap<Variable, TablePotential> getProbsAndUtilities (ArrayList<Variable> variablesOfInterest)
        throws NotEnoughMemoryException,
        IncompatibleEvidenceException
    {
    	EvidenceCase evidence = getPostResolutionEvidence();
    	evidence.fuse(getPreResolutionEvidence(), true);
    	
        HashMap<Variable, TablePotential> probsAndUtilities;
        probsAndUtilities = new HashMap<Variable, TablePotential> ();
        // List of variables to sample
        ArrayList<Variable> variablesToSample = new ArrayList<Variable>();

        if(probNet.getNetworkType ().equals (TuningNetworkType.getUniqueInstance ()))
        {
            for(Variable variable:  variablesOfInterest)
            {
                if(probNet.getProbNode (variable).getNodeType () == NodeType.DECISION && !evidence.contains (variable))
                {
                    try
                    {
                        evidence.addFinding (new Finding (variable, 1));
                    }
                    catch (InvalidStateException e)
                    {
                        e.printStackTrace();
                    }
                }
            }
        }
        
        // Build link restrictions list
        List<Potential> linkRestrictions = new ArrayList<> ();
        for(Link link:  probNet.getGraph ().getLinks ())
        {
            if(link.hasRestrictions ())
            {
                linkRestrictions.add (link.getRestrictionsPotential ());
            }
        }
        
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
        
        // Apply penalty for utility nodes without observed parents
        // TODO Remove this Hack ASAP
        if(probNet.additionalProperties.containsKey ("unobservedUtilityPenalty"))
        {
            int utilityPenalty = Integer.parseInt (probNet.additionalProperties.get ("unobservedUtilityPenalty").toString ());
            for(int i= 0; i < potentialsToSample.size (); ++i)
            {
                Potential potential = potentialsToSample.get (i);
                if(potential.getPotentialRole() == PotentialRole.UTILITY && !evidence.existsEvidence(potential.getVariables ()))
                {
                    if(potential instanceof TablePotential)
                    {
                        TablePotential potentialCopy = (TablePotential)potential.copy ();
                        double[] values = potentialCopy.values;
                        for(int j = 0; j < values.length; ++j)
                        {
                            values[j] /= utilityPenalty;
                        }
                        potentialsToSample.set (i, potentialCopy);
                    }
                }
            }       
        }
        
        // List of Variables of Evidence
        ArrayList<Variable> variablesOfEvidence = evidence.getVariables ();
        ArrayList<Potential> potentialsOfEvidence = new ArrayList<Potential> ();
        for(Variable variable: variablesOfEvidence)
        {
        	try
        	{
        		potentialsOfEvidence.addAll (probNet.getProbNode (variable).getPotentials ());
        	}catch(NullPointerException e)
        	{
        		throw new NullPointerException("Variable " + variable.getName() + " has no Potential");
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
            double[] accumulatedProbability = null;
            if(NodeType.UTILITY != probNet.getProbNode(variable).getNodeType())
            {
            	accumulatedProbability = new double[variable.getNumStates ()];
            }else
            {
            	accumulatedProbability = new double[1];
            }
            for(int i= 0; i < accumulatedProbability.length; ++i)
            {
                accumulatedProbability[i]=0.0;
            }
            accumulatedProbabilities.add (accumulatedProbability);
        }        

        // Loop through sampling until we reach sample limit
        Random randomGenerator = new Random ();
        double accumulatedWeight = 0.0;
        HashMap<Variable, Double> utilities = new HashMap<Variable, Double> ();
        for (int i = 0; i < sampleSize; ++i)
        {
            // Sample
            for(Potential potential: potentialsToSample)
            {
            	if(potential.getPotentialRole() != PotentialRole.UTILITY)
            	{
            		sampledStateIndexes.put (potential.getVariable (0),
                                         potential.sample (randomGenerator, sampledStateIndexes));
            	}else
            	{
            		utilities.put(potential.getUtilityVariable(), potential.getUtility(sampledStateIndexes, utilities));
            	}
            }
            // Weight sample according to likelihood
            double weight = 1.0;
            for(Potential potential: potentialsOfEvidence)
            {
                // Ignore potentials that belong to parentless nodes as they are constant across samples
                if(potential.getVariables ().size () > 1 || potential.getProbability (sampledStateIndexes) == 0)
                {
                    weight*= potential.getProbability (sampledStateIndexes);
                }
            }
            for(Potential potential: linkRestrictions)
            {
                weight*= potential.getProbability (sampledStateIndexes);
            }            
            for(int j = 0; j < variablesOfInterest.size (); j++)
            {
            	if(accumulatedProbabilities.get(j).length > 1)
            	{
            		accumulatedProbabilities.get (j)[sampledStateIndexes.get(variablesOfInterest.get (j))] += weight;
            	}else
            	{
            		accumulatedProbabilities.get (j)[0] += utilities.get(variablesOfInterest.get(j)) * weight; 
            	}
            }
            accumulatedWeight += weight;
        }
        try
        {
	        // Normalize
	        for (int i=0; i < variablesOfInterest.size (); ++i){
	        	if(accumulatedProbabilities.get(i).length > 1)
	        	{
		            TablePotential jointProbability = new TablePotential (PotentialRole.JOINT_PROBABILITY,
		                                                                  variablesOfInterest.get (i));
		            jointProbability.values = accumulatedProbabilities.get (i);
		            probsAndUtilities.put (variablesOfInterest.get (i),
		                                         DiscretePotentialOperations.normalize (jointProbability));
	        	}else
	        	{
	        		TablePotential utility = new TablePotential(new ArrayList<Variable>(),
							PotentialRole.UTILITY, variablesOfInterest.get (i));
	        		utility.values[0]= accumulatedProbabilities.get(i)[0] / accumulatedWeight;
	        		probsAndUtilities.put (variablesOfInterest.get (i), utility);
	        	}
	        }
        }catch(NormalizeNullVectorException e)
        {
        	throw new IncompatibleEvidenceException(e.getMessage());
        }      
        return probsAndUtilities;
    }

    @Override
    public HashMap<Variable, TablePotential> getProbsAndUtilities ()
        throws NotEnoughMemoryException,
        IncompatibleEvidenceException
    {
        ArrayList<Variable> variablesOfInterest = probNet.getVariables ();
        return getProbsAndUtilities(variablesOfInterest);
		
    }  

    /**
     * Uses the algorithm by Kahn (1962)
     * @param probNet
     * @param variablesToSort
     */
    public static ArrayList<Variable> sortTopologically (ProbNet probNet, ArrayList<Variable> variablesToSort)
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


	@SuppressWarnings("restriction")
    @Override
	public HashMap<Variable, Potential> getOptimizedPolicies()
			throws NotEnoughMemoryException, IncompatibleEvidenceException {
        throw new sun.reflect.generics.reflectiveObjects.NotImplementedException();
	}

	@SuppressWarnings("restriction")
    @Override
	public TablePotential getGlobalUtility() throws NotEnoughMemoryException,
			IncompatibleEvidenceException {
	    throw new sun.reflect.generics.reflectiveObjects.NotImplementedException();
	}
	
	@SuppressWarnings("restriction")
    @Override
	public TablePotential getJointProbability(ArrayList<Variable> variables)
			throws NotEnoughMemoryException, IncompatibleEvidenceException {
        int[] dimensions = TablePotential.calculateDimensions (variables);
        int[] offsets = TablePotential.calculateOffsets (dimensions);
	    
	    
	    EvidenceCase evidence = getPostResolutionEvidence();
        evidence.fuse(getPreResolutionEvidence(), true);
        
        // Tuning Networks: Set evidence in all decision nodes
        if(probNet.getNetworkType ().equals (TuningNetworkType.getUniqueInstance ()))
        {
            for(Variable variable :  probNet.getVariables (NodeType.DECISION))
            {
                if(!evidence.contains (variable))
                {
                    try
                    {
                        evidence.addFinding (new Finding (variable, 1));
                    }
                    catch (InvalidStateException e)
                    {
                        e.printStackTrace();
                    }
                }
            }
        }
        
        // Build link restrictions list
        List<Potential> linkRestrictions = new ArrayList<> ();
        for(Link link:  probNet.getGraph ().getLinks ())
        {
            if(link.hasRestrictions ())
            {
                linkRestrictions.add (link.getRestrictionsPotential ());
            }
        }
        
        // List of variables to sample
        ArrayList<Variable> variablesToSample = new ArrayList<Variable>();

        for(Variable variable :  probNet.getVariables (NodeType.CHANCE))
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
                potentialsOfEvidence.addAll (probNet.getProbNode (variable).getPotentials ());
            }catch(NullPointerException e)
            {
                throw new NullPointerException("Variable " + variable.getName() + " has no Potential");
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
        
        TablePotential jointProbability = new TablePotential (variables, PotentialRole.JOINT_PROBABILITY);
        
        // Loop through sampling until we reach sample limit
        Random randomGenerator = new Random ();
        for (int i = 0; i < sampleSize; ++i)
        {
            // Sample
            for(Potential potential: potentialsToSample)
            {
                sampledStateIndexes.put (potential.getVariable (0),
                                     potential.sample (randomGenerator, sampledStateIndexes));
            }
            // Weight sample according to likelihood
            double weight = 1.0;
            for(Potential potential: potentialsOfEvidence)
            {
                // Ignore potentials that belong to parentless nodes as they are constant across samples
                if(potential.getVariables ().size () > 1 || potential.getProbability (sampledStateIndexes) == 0)
                {
                    weight*= potential.getProbability (sampledStateIndexes);
                }
            }
            for(Potential potential: linkRestrictions)
            {
                weight*= potential.getProbability (sampledStateIndexes);
            }
            
            jointProbability.values[getSampleIndex(variables, offsets, sampledStateIndexes)] += weight;
        }
        try
        {
            // Normalize
            DiscretePotentialOperations.normalize (jointProbability);
        }catch(NormalizeNullVectorException e)
        {
            throw new IncompatibleEvidenceException(e.getMessage());
        }      
        return jointProbability;
   }

	private int getSampleIndex (ArrayList<Variable> variables, int[] offsets,
                                HashMap<Variable, Integer> sampledStateIndexes)
    {
        int position = 0;
        for (int i = 0; i < variables.size (); i++)
        {
            Variable variable = variables.get (i);
            int indexVariable = variables.indexOf (variable);
            if (indexVariable != -1)
            {
                position += offsets[indexVariable] * sampledStateIndexes.get (variable);
            }
        }
        return position;
    }

    /**
	 * @return the sampleSize
	 */
	public int getSampleSize() {
		return sampleSize;
	}

	/**
	 * @param sampleSize the sampleSize to set
	 */
	public void setSampleSize(int sampleSize) {
		this.sampleSize = sampleSize;
	}
}
