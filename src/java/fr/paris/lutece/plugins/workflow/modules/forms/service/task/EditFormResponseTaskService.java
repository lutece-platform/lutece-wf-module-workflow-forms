/*
 * Copyright (c) 2002-2025, City of Paris
 * All rights reserved.
 *
 * Redistribution and use in source and binary forms, with or without
 * modification, are permitted provided that the following conditions
 * are met:
 *
 *  1. Redistributions of source code must retain the above copyright notice
 *     and the following disclaimer.
 *
 *  2. Redistributions in binary form must reproduce the above copyright notice
 *     and the following disclaimer in the documentation and/or other materials
 *     provided with the distribution.
 *
 *  3. Neither the name of 'Mairie de Paris' nor 'Lutece' nor the names of its
 *     contributors may be used to endorse or promote products derived from
 *     this software without specific prior written permission.
 *
 * THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
 * AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
 * IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
 * ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT HOLDERS OR CONTRIBUTORS BE
 * LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
 * CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
 * SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
 * INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
 * CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
 * ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
 * POSSIBILITY OF SUCH DAMAGE.
 *
 * License 1.0
 */
package fr.paris.lutece.plugins.workflow.modules.forms.service.task;

import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.util.RepeatedErrorLog;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;

import org.apache.commons.collections.CollectionUtils;
import org.apache.commons.lang3.StringUtils;

import fr.paris.lutece.plugins.forms.business.FormQuestionResponse;
import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.plugins.forms.business.FormResponseStep;
import fr.paris.lutece.plugins.forms.business.FormResponseStepHome;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.forms.business.QuestionHome;
import fr.paris.lutece.plugins.forms.business.Step;
import fr.paris.lutece.plugins.forms.business.StepHome;
import fr.paris.lutece.plugins.forms.service.EntryServiceManager;
import fr.paris.lutece.plugins.forms.service.FormService;
import fr.paris.lutece.plugins.forms.util.FormsConstants;
import fr.paris.lutece.plugins.forms.web.entrytype.IEntryDataService;
import fr.paris.lutece.plugins.genericattributes.business.Field;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.IEntryTypeService;
import fr.paris.lutece.plugins.workflow.modules.forms.business.EditFormResponseConfig;
import fr.paris.lutece.plugins.workflow.modules.forms.business.EditFormResponseConfigValue;
import fr.paris.lutece.plugins.workflowcore.service.config.ITaskConfigService;
import fr.paris.lutece.plugins.workflowcore.service.task.ITask;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.util.ReferenceList;

/**
 * This class is a service for the task {@link EditFormResponseTask}
 *
 */
@ApplicationScoped
@Named( "workflow-forms.editFormResponseTaskService" )
public class EditFormResponseTaskService implements IEditFormResponseTaskService
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final RepeatedErrorLog CONFIG_ERRORS = new RepeatedErrorLog( LOGGER );

    /** {0} the answer label, {1} the number of forms producing it, {2} the number of forms carrying the code */
    private static final String PROPERTY_ANSWER_FORM_COUNT = "module.workflow.forms.task.editFormResponse.config.answerFormCount";

    /** {0} the answer label, {1} the number of different labels the forms give this value */
    private static final String PROPERTY_ANSWER_LABEL_CONFLICT = "module.workflow.forms.task.editFormResponse.config.answerLabelConflict";

    @Inject
    @Named( "workflow-forms.editFormResponseConfigService" )
    private ITaskConfigService _taskEditFormConfigService;

    @Inject
    private IFormsTaskService _formsTaskService;

    @Inject
    private FormService _formService;

    /**
     * {@inheritDoc}
     */
    @Override
    public List<Question> findQuestionsToEdit( ITask task, FormResponse formResponse )
    {
        EditFormResponseConfig config = _taskEditFormConfigService.findByPrimaryKey( task.getId( ) );
        List<Question> listFormQuestion = new ArrayList<>( );

        if ( config == null )
        {
            // a task added to an action and never configured offers no question to edit, instead of failing the whole action
            CONFIG_ERRORS.errorWithoutException( "config." + task.getId( ), "Workflow forms : task " + task.getId( ) + " offers no question to edit, it was never configured" );

            return listFormQuestion;
        }

        if ( config.isMultiform( ) )
        {
            Set<String> techCodeSet = config.getListConfigValues( ).stream( ).map( EditFormResponseConfigValue::getCode ).collect( Collectors.toSet( ) );

            for ( String codeTechnique : techCodeSet )
            {
                List<Question> questionList = QuestionHome.findByCode( codeTechnique );
                for ( Question question : questionList )
                {
                    Step step = StepHome.findByPrimaryKey( question.getIdStep( ) );
                    // a question left behind by a removed step belongs to no form
                    if ( step != null && step.getIdForm( ) == formResponse.getFormId( ) )
                    {
                        listFormQuestion.add( question );
                    }
                }
            }
        }
        else
        {
            // a mapping whose form or question was removed holds none: it is skipped rather than failing the whole action
            listFormQuestion = config.getListConfigValues( ).stream( )
                    .filter( cv -> cv.getForm( ) != null && cv.getQuestion( ) != null && cv.getForm( ).getId( ) == formResponse.getFormId( ) )
                    .map( EditFormResponseConfigValue::getQuestion ).collect( Collectors.toList( ) );
        }
        // a question whose entry is gone cannot be displayed nor saved: kept, it failed the action when the agent opened or submitted it
        listFormQuestion = new ArrayList<>( listFormQuestion );
        listFormQuestion.removeIf( question -> {
            if ( question != null && question.getEntry( ) == null )
            {
                CONFIG_ERRORS.errorWithoutException( task.getId( ) + ".entry." + question.getId( ),
                        "Workflow forms : task " + task.getId( ) + " skips the question " + question.getId( ) + ", it has no entry any more" );

                return true;
            }

            return false;
        } );
        listFormQuestion = addIteration( formResponse, listFormQuestion );
        return listFormQuestion;
    }

    /**
     * Adds the questions for iterations
     * 
     * @param formResponse
     *            the form response containing the iterations
     * @param listQuestion
     *            the list of questions to complete
     * @return the completed list of questions
     */
    private List<Question> addIteration( FormResponse formResponse, List<Question> listQuestion )
    {
        List<Question> listQuestionIteration = new ArrayList<>( );

        for ( Question question : listQuestion )
        {
            List<FormQuestionResponse> listFormQuestionResponse = _formsTaskService.findResponses( formResponse, question );

            if ( CollectionUtils.isEmpty( listFormQuestionResponse ) )
            {
                listQuestionIteration.add( question );
            }
            else
            {
                for ( FormQuestionResponse formQuestionResponse : listFormQuestionResponse )
                {
                    listQuestionIteration.add( formQuestionResponse.getQuestion( ) );
                }
            }
        }

        return listQuestionIteration;
    }

    @Override
    public void saveResponses( FormResponse formResponse, List<FormQuestionResponse> listFormQuestionResponse )
    {
        persistResponses( formResponse, listFormQuestionResponse );
        fireFormResponseUpdate( formResponse );
    }

    @Override
    public void persistResponses( FormResponse formResponse, List<FormQuestionResponse> listFormQuestionResponse )
    {
        for ( FormQuestionResponse formQuestionResponse : listFormQuestionResponse )
        {
            saveStep( formQuestionResponse );
            saveResponses( formQuestionResponse );
        }
    }

    @Override
    public void fireFormResponseUpdate( FormResponse formResponse )
    {
        _formService.fireFormResponseEventUpdate( formResponse );
    }

    /**
     * Saves the step associated to the specified form question response
     * 
     * @param formQuestionResponse
     *            the form question response
     */
    private void saveStep( FormQuestionResponse formQuestionResponse )
    {
        List<FormResponseStep> listFormResponseStep = FormResponseStepHome.findStepsByFormResponse( formQuestionResponse.getIdFormResponse( ) );
        boolean bFormResponseStepFound = listFormResponseStep.stream( )
                .anyMatch( formResponseStep -> formResponseStep.getStep( ).getId( ) == formQuestionResponse.getIdStep( ) );

        if ( !bFormResponseStepFound )
        {
            FormResponseStep formResponseStep = new FormResponseStep( );
            formResponseStep.setFormResponseId( formQuestionResponse.getIdFormResponse( ) );
            formResponseStep.setStep( StepHome.findByPrimaryKey( formQuestionResponse.getIdStep( ) ) );
            formResponseStep.setOrder( FormsConstants.ORDER_NOT_SET );

            FormResponseStepHome.create( formResponseStep );
        }
    }

    /**
     * Saves the question associated to the specified form question response
     * 
     * @param formQuestionResponse
     *            the form question response
     */
    private void saveResponses( FormQuestionResponse formQuestionResponse )
    {
        Question question = formQuestionResponse.getQuestion( );
        IEntryDataService dataService = EntryServiceManager.getInstance( ).getEntryDataService( question.getEntry( ).getEntryType( ) );
        dataService.save( formQuestionResponse );
    }

    @Override
    public ReferenceList selectAllTechnicalCode( boolean isBo )
    {
        ReferenceList referenceList = new ReferenceList( );
        List<Question> questionList = QuestionHome.getQuestionsList( );

        List<String> codeList = questionList.stream( ).filter( q -> (q.getEntry( ) != null && q.getEntry( ).isOnlyDisplayInBack( ) == isBo) )
        		.map( Question::getCode ).distinct( )
                .collect( Collectors.toList( ) );
        codeList.sort( Comparator.naturalOrder( ) );
        for ( String code : codeList )
        {
            referenceList.addItem( code, code );
        }
        return referenceList;
    }

    @Override
    public CodeAnswers getAnswersByCode( String strCode, Locale locale )
    {
        ReferenceList refList = new ReferenceList( );
        refList.addItem( "", "" );

        Map<String, Set<Integer>> mapFormsByValue = new LinkedHashMap<>( );
        Map<String, Set<String>> mapLabelsByValue = new HashMap<>( );
        // the questions carrying the code may have been removed since it was chosen: no form, no answer, instead of failing the screen
        Set<Integer> setForm = collectAnswersByCode( strCode, mapFormsByValue, mapLabelsByValue );

        for ( Map.Entry<String, Set<Integer>> entry : mapFormsByValue.entrySet( ) )
        {
            Set<String> setLabel = mapLabelsByValue.get( entry.getKey( ) );
            String strLabel = setLabel.iterator( ).next( );

            if ( setLabel.size( ) > 1 )
            {
                // the same value does not mean the same thing everywhere: whoever configures the task has to go and look, and a label
                // picked among the others would hide that
                strLabel = I18nService.getLocalizedString( PROPERTY_ANSWER_LABEL_CONFLICT, new Object [ ] {
                        strLabel, setLabel.size( )
                }, locale );
            }

            if ( entry.getValue( ).size( ) < setForm.size( ) )
            {
                // only the answers some forms do not produce carry the count: written on every line, it would stop being read
                strLabel = I18nService.getLocalizedString( PROPERTY_ANSWER_FORM_COUNT, new Object [ ] {
                        strLabel, entry.getValue( ).size( ), setForm.size( )
                }, locale );
            }

            refList.addItem( entry.getKey( ), strLabel );
        }

        return new CodeAnswers( refList, setForm.size( ) );
    }

    /**
     * Walks the questions carrying a code and gathers their answer choices by value. The value is the key, not the field: each form has
     * its own fields, and the task matches the saved response on the value.
     *
     * @param strCode
     *            the technical code
     * @param mapFormsByValue
     *            filled with, per answer value, the forms producing it, in encounter order
     * @param mapLabelsByValue
     *            filled with, per answer value, every label the forms give it
     * @return the forms carrying the code
     */
    private Set<Integer> collectAnswersByCode( String strCode, Map<String, Set<Integer>> mapFormsByValue, Map<String, Set<String>> mapLabelsByValue )
    {
        Set<Integer> setForm = new HashSet<>( );

        for ( Question question : QuestionHome.findByCode( strCode ) )
        {
            Step step = StepHome.findByPrimaryKey( question.getIdStep( ) );

            if ( step == null || question.getEntry( ) == null || question.getEntry( ).getFields( ) == null )
            {
                // a question whose step or entry is gone says nothing about the forms producing a value
                CONFIG_ERRORS.errorWithoutException( "code." + strCode + ".question." + question.getId( ),
                        "Workflow forms : the question " + question.getId( ) + " carrying the code " + strCode + " cannot be read, it is left out of the answer list" );

                continue;
            }

            setForm.add( step.getIdForm( ) );

            for ( Field field : question.getEntry( ).getFields( ) )
            {
                if ( isAnswerChoice( field ) )
                {
                    mapFormsByValue.computeIfAbsent( field.getValue( ), v -> new HashSet<>( ) ).add( step.getIdForm( ) );
                    // every label this value is given, not the first one met: keeping only one would show agreement where the forms disagree
                    mapLabelsByValue.computeIfAbsent( field.getValue( ), v -> new LinkedHashSet<>( ) ).add( answerLabel( field ) );
                }
            }
        }

        return setForm;
    }

    /**
     * An answer choice that can be saved: genatt_field.value is nullable, and a choice with no value cannot be saved as a response and
     * collides with the empty choice opening the list
     *
     * @param field
     *            the field
     * @return true for an answer choice holding a value
     */
    static boolean isAnswerChoice( Field field )
    {
        return IEntryTypeService.FIELD_ANSWER_CHOICE.equals( field.getCode( ) ) && StringUtils.isNotEmpty( field.getValue( ) );
    }

    /**
     * The label of an answer choice: genatt_field.title is nullable, and the value at least names the answer
     *
     * @param field
     *            the field
     * @return the label
     */
    static String answerLabel( Field field )
    {
        return StringUtils.defaultIfEmpty( field.getTitle( ), field.getValue( ) );
    }

    @Override
    public ReferenceList getResponseReferenceList( int idQuestion )
    {
        ReferenceList refList = new ReferenceList( );
        refList.addItem( "", "" );
        if ( idQuestion != -1 )
        {
            Question question = QuestionHome.findByPrimaryKey( idQuestion );
            // a question removed since, or whose entry is gone, offers no answer instead of failing the screen
            if ( question == null || question.getEntry( ) == null || question.getEntry( ).getFields( ) == null )
            {
                return refList;
            }
            for ( Field field : question.getEntry( ).getFields( ) )
            {
                if ( isAnswerChoice( field ) )
                {
                    refList.addItem( field.getValue( ), answerLabel( field ) );
                }
            }
        }
        return refList;
    }
}
