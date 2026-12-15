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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

import javax.inject.Inject;
import javax.inject.Named;
import javax.servlet.http.HttpServletRequest;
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
import fr.paris.lutece.portal.service.i18n.I18nService;
import fr.paris.lutece.portal.service.util.AppLogService;

/**
 * This class is a task to edit a form response
 *
 */
public class EditFormResponseAutoUpdateTask extends SimpleTask
{
    private final IFormsTaskService _formsTaskService;

    @Inject
    private IEditFormResponseTaskService _editFormResponseTaskService;

    @Inject
    @Named( "workflow-forms.editFormResponseConfigService" )
    private ITaskConfigService _taskEditFormConfigService;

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
            AppLogService.error( "Workflow forms : task {} writes nothing, it was never configured", getId( ) );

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
        
        List<FormQuestionResponse> listFormQuestionResponse = new ArrayList<>( FormQuestionResponseHome
                .getFormQuestionResponseListByFormResponse( formResponse.getId( ) ) );
        List<FormQuestionResponse> listFormQuestionResponseToSave = new ArrayList<>( );
        // the responses an earlier configured value already wrote on : a later value of the same question adds to them instead of replacing
        Set<FormQuestionResponse> setWritten = Collections.newSetFromMap( new IdentityHashMap<>( ) );
        for ( EditFormResponseConfigValue configValue : configValueList )
        {
            // the whole list is filtered again for each configured value : narrowing the list being iterated left the second value and the ones
            // after it nothing to match, and they all fell into the branch that builds a response from nothing
            // a configuration whose question was removed holds no question : it matches nothing, and the guard below logs it and moves on
            List<FormQuestionResponse> listMatching;

            // a workflow may serve several forms : a value configured on a question of another form does not concern this response, and writing it
            // gave the response an answer and a step of that other form. The task letting an agent edit a response already filters this way
            if ( !config.isMultiform( ) && ( configValue.getForm( ) == null || configValue.getForm( ).getId( ) != formResponse.getFormId( ) ) )
            {
                continue;
            }

            if ( config.isMultiform( ) )
            {
                listMatching = listFormQuestionResponse.stream( ).filter( fqr -> fqr.getQuestion( ).getCode( ).equals( configValue.getCode( ) ) )
                        .collect( Collectors.toList( ) );
            }
            else
                if ( configValue.getQuestion( ) == null )
                {
                    listMatching = Collections.emptyList( );
                }
                else
                {
                    listMatching = listFormQuestionResponse.stream( ).filter( fqr -> fqr.getQuestion( ).getId( ) == configValue.getQuestion( ).getId( ) )
                            .collect( Collectors.toList( ) );
                }

            if ( listMatching.isEmpty( ) )
            {
                Question question = findQuestion( configValue, config.isMultiform( ), formResponse );

                if ( question == null || question.getEntry( ) == null )
                {
                    // in multiform the configuration names a code and holds no question at all : reading one from it threw, and the whole
                    // workflow action failed with it, leaving the response in the state it came from
                    AppLogService.error( "Workflow forms : task {} writes nothing on the response {}, the form {} carries no question for {}", getId( ),
                            formResponse.getId( ), formResponse.getFormId( ),
                            config.isMultiform( ) ? "the code " + configValue.getCode( ) : "this configuration" );

                    continue;
                }

                FormQuestionResponse questionResponse = new FormQuestionResponse( );
                Response response = new Response( );
                response.setEntry( question.getEntry( ) );
                questionResponse.setQuestion( question );
                questionResponse.setIdStep( question.getIdStep( ) );
                questionResponse.setEntryResponse( new ArrayList<>( Arrays.asList( response ) ) );
                questionResponse.setIdFormResponse( formResponse.getId( ) );
                // kept with the others, so that a later value of the same question finds it instead of building a second one
                listFormQuestionResponse.add( questionResponse );
                listMatching = Collections.singletonList( questionResponse );
            }

            // a repeatable group gives a question one response per iteration : only the first one was written, the others kept their value
            for ( FormQuestionResponse questionResponse : listMatching )
            {
                if ( questionResponse.getQuestion( ).getEntry( ) == null )
                {
                    // a question whose entry is gone still holds the answers given before: writing on it threw, and the whole action failed
                    AppLogService.error( "Workflow forms : task {} writes nothing on the response {}, the question {} has no entry any more", getId( ),
                            formResponse.getId( ), questionResponse.getQuestion( ).getId( ) );

                    continue;
                }

                if ( !setAnswer( questionResponse, configValue.getResponse( ), setWritten.contains( questionResponse ) ) )
                {
                    // the value was written even when no choice of this question carried it, giving a response that names an answer the form
                    // does not offer. Multiform makes it reachable : the forms carrying one code need not offer the same choices
                    AppLogService.error( "Workflow forms : task {} writes nothing on the response {}, the question {} offers no answer valued {}",
                            getId( ), formResponse.getId( ), questionResponse.getQuestion( ).getId( ), configValue.getResponse( ) );

                    continue;
                }

                if ( setWritten.add( questionResponse ) )
                {
                    listFormQuestionResponseToSave.add( questionResponse );
                }
            }
        }
        _editFormResponseTaskService.saveResponses( formResponse, listFormQuestionResponseToSave );
        FormResponseService.getInstance( ).saveFormResponse( formResponse );
    }

    /**
     * The question a configured value designates for this response.
     *
     * In multiform the configuration names a technical code and keeps no question : several forms carry that code, so the one that answers is the
     * question of the form this response was filled on, the way the task that lets an agent edit a response already resolves it.
     *
     * @param configValue
     *            the configured value
     * @param bMultiform
     *            whether the configuration designates its question by code
     * @param formResponse
     *            the response being processed
     * @return the question, or null when the form carries none
     */
    private Question findQuestion( EditFormResponseConfigValue configValue, boolean bMultiform, FormResponse formResponse )
    {
        if ( !bMultiform )
        {
            return configValue.getQuestion( );
        }

        for ( Question question : QuestionHome.findByCode( configValue.getCode( ) ) )
        {
            Step step = StepHome.findByPrimaryKey( question.getIdStep( ) );

            if ( step != null && step.getIdForm( ) == formResponse.getFormId( ) )
            {
                return question;
            }
        }

        return null;
    }

    /**
     * Writes the configured value on the response, and the choice carrying it when the question offers choices.
     *
     * A question without a choice holds free text, which the configuration screen lets an administrator type : such a value is written as it is. A
     * question with choices only accepts one of them, otherwise the response would name an answer the form does not offer.
     *
     * The value replaces every value the response held : writing only the first one left the other boxes of a checkbox ticked. The configuration
     * screen lets an administrator give one question several values, so on a question taking several values the ones after the first are added;
     * on any other question the last one wins, as before.
     *
     * @param questionResponse
     *            the response to write on
     * @param strValue
     *            the configured value
     * @param bWritten
     *            whether an earlier configured value already wrote on this response during this run
     * @return false when the question has choices and none of them carries this value
     */
    private boolean setAnswer( FormQuestionResponse questionResponse, String strValue, boolean bWritten )
    {
        Entry entry = questionResponse.getQuestion( ).getEntry( );
        Field fieldChoice = null;
        List<Field> listChoice = entry.getFields( ).stream( ).filter( field -> IEntryTypeService.FIELD_ANSWER_CHOICE.equals( field.getCode( ) ) )
                .collect( Collectors.toList( ) );

        if ( !listChoice.isEmpty( ) )
        {
            // genatt_field.value is nullable, and comparing from the field threw on the first one holding none
            fieldChoice = listChoice.stream( ).filter( field -> StringUtils.equals( field.getValue( ), strValue ) ).findFirst( ).orElse( null );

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
        // the response kept may be any of the former values, and its rank with it : the values added after it follow from 0
        response.setSortOrder( 0 );

        if ( fieldChoice != null )
        {
            response.setField( fieldChoice );
        }

        // the store of plugin-forms removes the saved values and inserts these : the response holds this one value only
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
        IEntryTypeService entryTypeService = EntryTypeServiceManager.getEntryTypeService( entry );

        return entryTypeService instanceof AbstractEntryTypeCheckBox || entryTypeService instanceof AbstractEntryTypeSelectOrder;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    public void doRemoveConfig( )
    {
        _taskEditFormConfigService.remove( getId( ) );
    }
}
