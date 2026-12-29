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

import fr.paris.lutece.portal.service.util.RepeatedErrorLog;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import jakarta.enterprise.context.Dependent;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpServletRequest;

import org.apache.commons.lang3.StringUtils;

import fr.paris.lutece.plugins.forms.business.FormQuestionResponse;
import fr.paris.lutece.plugins.forms.business.FormQuestionResponseHome;
import fr.paris.lutece.plugins.forms.business.FormResponse;
import fr.paris.lutece.plugins.forms.business.FormResponseHome;
import fr.paris.lutece.plugins.forms.business.Question;
import fr.paris.lutece.plugins.forms.business.QuestionHome;
import fr.paris.lutece.plugins.forms.business.Step;
import fr.paris.lutece.plugins.forms.business.StepHome;
import fr.paris.lutece.plugins.forms.service.FormResponseService;
import fr.paris.lutece.plugins.genericattributes.business.Entry;
import fr.paris.lutece.plugins.genericattributes.business.Field;
import fr.paris.lutece.plugins.genericattributes.business.Response;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.AbstractEntryTypeCheckBox;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.AbstractEntryTypeSelectOrder;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.EntryTypeServiceManager;
import fr.paris.lutece.plugins.genericattributes.service.entrytype.IEntryTypeService;
import fr.paris.lutece.plugins.workflow.modules.forms.business.EditFormResponseConfig;
import fr.paris.lutece.plugins.workflow.modules.forms.business.EditFormResponseConfigValue;
import fr.paris.lutece.plugins.workflowcore.business.resource.ResourceHistory;
import fr.paris.lutece.plugins.workflowcore.service.config.ITaskConfigService;
import fr.paris.lutece.plugins.workflowcore.service.task.SimpleTask;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import fr.paris.lutece.portal.service.i18n.I18nService;

/**
 * This class is a task to edit a form response
 *
 */
@Dependent
@Named( "workflow-forms.editFormResponseAutoUpdateTask" )
public class EditFormResponseAutoUpdateTask extends SimpleTask
{
    private static final Logger LOGGER = LogManager.getLogger( );
    private static final RepeatedErrorLog CONFIG_ERRORS = new RepeatedErrorLog( LOGGER );
    private final IFormsTaskService _formsTaskService;

    @Inject
    private IEditFormResponseTaskService _editFormResponseTaskService;

    @Inject
    @Named( "workflow-forms.editFormResponseConfigService" )
    private ITaskConfigService _taskEditFormConfigService;

    @Inject
    private FormResponseService _formResponseService;

    // Message
    private static final String MESSAGE_TASK_TITLE = "module.workflow.forms.task.editFormResponseAutoUpdate.title";

    /**
     * Constructor
     * 
     * @param formsTaskService
     *            the form task service
     */
    @Inject
    public EditFormResponseAutoUpdateTask( IFormsTaskService formsTaskService )
    {
        _formsTaskService = formsTaskService;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public String getTitle( Locale local )
    {
        return I18nService.getLocalizedString( MESSAGE_TASK_TITLE, local );
    }

    @Override
    public void processTask( int nIdResourceHistory, HttpServletRequest request, Locale locale )
    {
        EditFormResponseConfig config = _taskEditFormConfigService.findByPrimaryKey( getId( ) );

        if ( config == null )
        {
            // a task added to an action and never configured has nothing to write: reading its configuration threw, and the whole workflow
            // action failed with it
            LOGGER.error( "Workflow forms : task {} writes nothing, it was never configured", getId( ) );

            return;
        }

        List<EditFormResponseConfigValue> configValueList = config.getListConfigValues( );
        ResourceHistory resourceHistory = _formsTaskService.findResourceHistory( nIdResourceHistory );
        
        if ( resourceHistory == null )
        {
            return;
        }
        
        FormResponse formResponse = FormResponseHome.findByPrimaryKey( resourceHistory.getIdResource( ) );
        if ( formResponse == null )
        {
            return;
        }
        
        // a response built for a question the form response had no answer for is added to this list, so that a later value of the same question
        // finds it instead of building a second one
        List<FormQuestionResponse> listFormQuestionResponse = new ArrayList<>(
                FormQuestionResponseHome.getFormQuestionResponseListByFormResponse( formResponse.getId( ) ) );
        List<FormQuestionResponse> listFormQuestionResponseToSave = new ArrayList<>( );
        // the responses an earlier configured value already wrote on: a later value of the same question adds to them instead of replacing
        Set<FormQuestionResponse> setWritten = Collections.newSetFromMap( new IdentityHashMap<>( ) );
        for ( EditFormResponseConfigValue configValue : configValueList )
        {
            listFormQuestionResponseToSave
                    .addAll( prepareQuestionResponses( configValue, config.isMultiform( ), formResponse, listFormQuestionResponse, setWritten ) );
        }
        _editFormResponseTaskService.saveResponses( formResponse, listFormQuestionResponseToSave );
        _formResponseService.saveFormResponse( formResponse );
    }

    /**
     * Writes a configured value on the question responses of the form response it designates, and returns the ones written on for the first time
     * during this run.
     *
     * Every response of the question is written on: a repeatable group gives a question one response per iteration. A value it cannot write is
     * skipped, logged when it is a configuration error, and the action goes on with the other values: a mono-form value configured on another form
     * (a workflow may serve several forms), a question removed since, a form carrying no question for the code in multiform, a question whose entry
     * is gone, a value none of the choices of the question carries.
     *
     * @param configValue
     *            the configured value
     * @param bMultiform
     *            true if the configuration designates its questions by code
     * @param formResponse
     *            the form response being processed
     * @param listFormQuestionResponse
     *            all the question responses of the form response; a response built for a question without answer yet is added to it
     * @param setWritten
     *            the question responses the earlier configured values of this run wrote on; the ones written on here are added to it
     * @return the question responses to save that were not written on before during this run, empty if the value is skipped
     */
    List<FormQuestionResponse> prepareQuestionResponses( EditFormResponseConfigValue configValue, boolean bMultiform, FormResponse formResponse,
            List<FormQuestionResponse> listFormQuestionResponse, Set<FormQuestionResponse> setWritten )
    {
        // a workflow may serve several forms: a value configured on a question of another form does not concern this response, and writing it gave
        // the response an answer and a step of that other form. The task letting an agent edit a response already filters this way
        if ( !bMultiform && ( configValue.getForm( ) == null || configValue.getForm( ).getId( ) != formResponse.getFormId( ) ) )
        {
            return Collections.emptyList( );
        }

        List<FormQuestionResponse> listMatching = findQuestionResponses( listFormQuestionResponse, configValue, bMultiform );

        if ( listMatching.isEmpty( ) )
        {
            Question question = findQuestion( configValue, bMultiform, formResponse.getFormId( ) );

            if ( question == null || question.getEntry( ) == null )
            {
                // in multiform the configuration names a code and holds no question at all, and in mono-form the question may have been removed:
                // reading one from it threw, and the whole workflow action failed with it
                CONFIG_ERRORS.errorWithoutException( getId( ) + ".question." + configValue.getCode( ), "Workflow forms : task " + getId( ) + " writes nothing on the response "
                        + formResponse.getId( ) + ", the form " + formResponse.getFormId( ) + " carries no question for "
                        + ( bMultiform ? "the code " + configValue.getCode( ) : "this configuration" ) );

                return Collections.emptyList( );
            }

            FormQuestionResponse questionResponse = new FormQuestionResponse( );
            Response response = new Response( );
            response.setEntry( question.getEntry( ) );
            questionResponse.setQuestion( question );
            questionResponse.setIdStep( question.getIdStep( ) );
            questionResponse.setEntryResponse( new ArrayList<>( Arrays.asList( response ) ) );
            questionResponse.setIdFormResponse( formResponse.getId( ) );
            listFormQuestionResponse.add( questionResponse );
            listMatching = Collections.singletonList( questionResponse );
        }

        List<FormQuestionResponse> listWritten = new ArrayList<>( );

        // a repeatable group gives a question one response per iteration: only the first one was written, the others kept their value
        for ( FormQuestionResponse questionResponse : listMatching )
        {
            if ( questionResponse.getQuestion( ).getEntry( ) == null )
            {
                // a question whose entry is gone cannot be written on: reading its fields threw, and the whole action failed
                CONFIG_ERRORS.errorWithoutException( getId( ) + ".entry." + questionResponse.getQuestion( ).getId( ), "Workflow forms : task " + getId( )
                        + " writes nothing on the response " + formResponse.getId( ) + ", the question " + questionResponse.getQuestion( ).getId( ) + " has no entry any more" );

                continue;
            }
            if ( !setAnswer( questionResponse, configValue.getResponse( ), setWritten.contains( questionResponse ) ) )
            {
                // the value was written even when no choice of this question carried it, giving a response that names an answer the form does
                // not offer. Multiform makes it reachable: the forms carrying one code need not offer the same choices
                CONFIG_ERRORS.errorWithoutException( getId( ) + ".answer." + questionResponse.getQuestion( ).getId( ), "Workflow forms : task " + getId( )
                        + " writes nothing on the response " + formResponse.getId( ) + ", the question " + questionResponse.getQuestion( ).getId( )
                        + " does not offer the answer of the configuration" );

                continue;
            }
            if ( setWritten.add( questionResponse ) )
            {
                listWritten.add( questionResponse );
            }
        }

        return listWritten;
    }

    /**
     * The question a configured value designates for a response with no answer for it yet. In multiform the configuration names a technical code and
     * keeps no question: several forms carry that code, so the one that answers is the question of the form the response was filled on, the way the
     * task that lets an agent edit a response resolves it.
     *
     * @param configValue
     *            the configured value
     * @param bMultiform
     *            true if the configuration designates its questions by code
     * @param nIdForm
     *            the form of the response
     * @return the question, or null when the form carries none (or the question was removed)
     */
    private static Question findQuestion( EditFormResponseConfigValue configValue, boolean bMultiform, int nIdForm )
    {
        if ( !bMultiform )
        {
            return configValue.getQuestion( );
        }

        for ( Question question : QuestionHome.findByCode( configValue.getCode( ) ) )
        {
            Step step = StepHome.findByPrimaryKey( question.getIdStep( ) );

            // a question left behind by a removed step belongs to no form
            if ( step != null && step.getIdForm( ) == nIdForm )
            {
                return question;
            }
        }

        return null;
    }

    /**
     * Writes the configured value on the response, and the choice carrying it when the question offers choices. A question without a choice holds
     * free text, which the configuration screen lets an administrator type: such a value is written as it is. A question with choices only accepts
     * one of them, otherwise the response would name an answer the form does not offer.
     *
     * The value replaces every value the response held: writing only the first one left the other boxes of a checkbox ticked. The configuration
     * screen lets an administrator give one question several values, so on a question taking several values the ones after the first are added; on
     * any other question the last one wins.
     *
     * @param questionResponse
     *            the question response to write on
     * @param strValue
     *            the configured value
     * @param bWritten
     *            whether an earlier configured value already wrote on this response during this run
     * @return false when the question has choices and none of them carries this value
     */
    static boolean setAnswer( FormQuestionResponse questionResponse, String strValue, boolean bWritten )
    {
        Entry entry = questionResponse.getQuestion( ).getEntry( );
        List<Field> listChoice = entry.getFields( ) == null ? new ArrayList<>( )
                : entry.getFields( ).stream( ).filter( field -> IEntryTypeService.FIELD_ANSWER_CHOICE.equals( field.getCode( ) ) )
                        .collect( Collectors.toList( ) );
        Field fieldChoice = null;

        if ( !listChoice.isEmpty( ) )
        {
            fieldChoice = findFieldByValue( listChoice, strValue );

            if ( fieldChoice == null )
            {
                return false;
            }
        }

        List<Response> listResponse = questionResponse.getEntryResponse( ) == null ? new ArrayList<>( ) : questionResponse.getEntryResponse( );

        if ( bWritten && isMultipleValue( entry ) )
        {
            if ( listResponse.stream( ).noneMatch( r -> StringUtils.equals( r.getResponseValue( ), strValue ) ) )
            {
                Response response = new Response( );
                response.setEntry( entry );
                response.setIterationNumber( questionResponse.getQuestion( ).getIterationNumber( ) );
                response.setResponseValue( strValue );
                response.setField( fieldChoice );
                response.setSortOrder( listResponse.size( ) );

                listResponse = new ArrayList<>( listResponse );
                listResponse.add( response );
                questionResponse.setEntryResponse( listResponse );
            }

            return true;
        }

        Response response;

        if ( listResponse.isEmpty( ) )
        {
            response = new Response( );
            response.setEntry( entry );
            response.setIterationNumber( questionResponse.getQuestion( ).getIterationNumber( ) );
        }
        else
        {
            response = listResponse.get( 0 );
        }

        response.setResponseValue( strValue );
        // the response kept may be any of the former values, and its rank with it: the values added after it follow from 0
        response.setSortOrder( 0 );

        if ( fieldChoice != null )
        {
            response.setField( fieldChoice );
        }

        // the store of plugin-forms removes the saved values and inserts these: the response holds this one value only
        questionResponse.setEntryResponse( new ArrayList<>( Collections.singletonList( response ) ) );

        return true;
    }

    /**
     * Whether a response to this entry holds several values, one per ticked box or ordered choice.
     *
     * @param entry
     *            the entry of the question
     * @return true for a checkbox or an ordered choice list
     */
    private static boolean isMultipleValue( Entry entry )
    {
        if ( entry.getEntryType( ) == null )
        {
            return false;
        }

        IEntryTypeService entryTypeService = EntryTypeServiceManager.getEntryTypeService( entry );

        return entryTypeService instanceof AbstractEntryTypeCheckBox || entryTypeService instanceof AbstractEntryTypeSelectOrder;
    }

    /**
     * Finds, among all the question responses of the form response, the ones of the question of a configured value: by question code for a multiform
     * configuration, by question id otherwise. A question of a repeatable group has one response per iteration, they are all returned. Each
     * configured value is searched in the whole list, whatever the values processed before.
     *
     * @param listFormQuestionResponse
     *            all the question responses of the form response
     * @param configValue
     *            the configured value
     * @param bMultiform
     *            true if the configuration applies to several forms (questions matched by code)
     * @return the question responses of the question of the configured value, empty if the form response has none, or if the question was removed
     */
    static List<FormQuestionResponse> findQuestionResponses( List<FormQuestionResponse> listFormQuestionResponse, EditFormResponseConfigValue configValue,
            boolean bMultiform )
    {
        return listFormQuestionResponse.stream( )
                .filter( fqr -> bMultiform ? fqr.getQuestion( ).getCode( ).equals( configValue.getCode( ) )
                        // a mapping whose question was removed since holds none: it matches nothing
                        : configValue.getQuestion( ) != null && fqr.getQuestion( ).getId( ) == configValue.getQuestion( ).getId( ) )
                .collect( Collectors.toList( ) );
    }

    /**
     * Finds the field of an entry whose value is the configured response. The fields of an entry may have no value (a text entry has configuration
     * fields without value), they never match.
     *
     * @param listFields
     *            the fields of the entry
     * @param strValue
     *            the configured response
     * @return the last field whose value is the configured response, or null if none
     */
    static Field findFieldByValue( List<Field> listFields, String strValue )
    {
        Field fieldFound = null;
        if ( listFields != null )
        {
            for ( Field field : listFields )
            {
                if ( field.getValue( ) != null && field.getValue( ).equals( strValue ) )
                {
                    fieldFound = field;
                }
            }
        }
        return fieldFound;
    }
}
